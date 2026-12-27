import CrossfitterCore
import Foundation
import Observation
import OSLog

let appLog = Logger(subsystem: "com.urifridland.crossfitter", category: "app")

@MainActor @Observable
final class AppModel {
    static let shared = AppModel()

    private struct Saved: Codable {
        var book = RecordBook()
        var workouts: [DayWorkout] = []
        var hiddenTracks: Set<String> = []
        var dismissedPrompts: Set<String> = []
        var receivedFromWatch: [UUID] = []
        var reminderMinutes = 20 * 60
        var lastRefresh: Date?
        // Optional, because files written by earlier versions do not have these.
        var crossfitStart: Day?
        var bookings: [Booking]?
        var backupBookmark: Data?
        var backupName: String?
    }

    private var saved = Saved()
    private(set) var isSignedIn = false
    private(set) var isRefreshing = false
    private(set) var refreshError: String?
    /// Set when the data file could not be used, so a broken file is never mistaken for an empty log.
    private(set) var storageProblem: String?
    private(set) var backupProblem: String?
    private(set) var lastBackup: Date?
    private var writtenBackup: Backup?
    var form: EntryForm?

    static let historyDays = 30
    private static let promptDays = 7

    private let arbox = ArboxClient()
    private let file = URL.applicationSupportDirectory.appending(path: "crossfitter.json")

    private init() {
        isSignedIn = Keychain.tokens != nil
        load()
    }

    // MARK: Records

    var book: RecordBook { saved.book }

    func save(_ entry: LiftEntry) {
        saved.book.lifts.removeAll { $0.id == entry.id }
        saved.book.lifts.append(entry)
        persist()
    }

    func save(_ entry: BenchmarkEntry) {
        saved.book.benchmarks.removeAll { $0.id == entry.id }
        saved.book.benchmarks.append(entry)
        persist()
    }

    func delete(entry id: UUID) {
        saved.book.lifts.removeAll { $0.id == id }
        saved.book.benchmarks.removeAll { $0.id == id }
        persist()
    }

    func importBook(_ book: RecordBook) -> Int {
        let added = saved.book.merge(book)
        persist()
        return added
    }

    /// The watch may deliver an entry twice; one already received stays deleted if it was deleted here.
    func receiveFromWatch(lift: LiftEntry?, benchmark: BenchmarkEntry?) {
        guard let id = lift?.id ?? benchmark?.id, !saved.receivedFromWatch.contains(id) else { return }
        saved.receivedFromWatch = (saved.receivedFromWatch + [id]).suffix(200)
        if let lift { saved.book.lifts.append(lift) }
        if let benchmark { saved.book.benchmarks.append(benchmark) }
        persist()
    }

    // MARK: Workouts

    var lastRefresh: Date? { saved.lastRefresh }

    var trackNames: [String] {
        Set(saved.workouts.flatMap(\.tracks).map(\.category)).union(saved.hiddenTracks).sorted()
    }

    func isTrackVisible(_ name: String) -> Bool { !saved.hiddenTracks.contains(name) }

    func setTrack(_ name: String, visible: Bool) {
        if visible { saved.hiddenTracks.remove(name) } else { saved.hiddenTracks.insert(name) }
        persist()
    }

    var crossfitStart: Day? {
        get { saved.crossfitStart }
        set {
            saved.crossfitStart = newValue
            persist()
        }
    }

    private var visibleWorkouts: [DayWorkout] {
        saved.workouts.map { DayWorkout(day: $0.day, tracks: $0.tracks.filter { isTrackVisible($0.category) }) }
    }

    func tracks(on day: Day) -> [WorkoutTrack] {
        visibleWorkouts.first { $0.day == day }?.tracks ?? []
    }

    func signIn(email: String, password: String) async throws {
        let tokens = try await arbox.login(email: email, password: password)
        try Keychain.store(tokens)
        isSignedIn = true
        await Reminders.requestPermission()
        await refreshWorkouts()
    }

    func signOut() {
        Keychain.clear()
        isSignedIn = false
        saved.workouts = []
        saved.bookings = nil
        saved.lastRefresh = nil
        refreshError = nil
        persist()
    }

    func refreshIfStale() async {
        if missingHistory.isEmpty, let last = saved.lastRefresh, Date().timeIntervalSince(last) < 15 * 60, Day(last) == .today { return }
        await refreshWorkouts()
    }

    /// Past days never loaded, newest first.
    private var missingHistory: [Day] {
        let stored = Set(saved.workouts.map(\.day))
        return (1...Self.historyDays).map { Day.today.adding(days: -$0) }.filter { !stored.contains($0) }
    }

    func bookings(on day: Day) -> [Booking] { saved.bookings?.filter { $0.day == day } ?? [] }

    private func loadBookings(tokens: ArboxClient.Tokens) async throws {
        let bookings = try await arbox.bookings(from: Day.today.adding(days: -Self.promptDays), to: Day.today.adding(days: 6), tokens: tokens)
        guard Keychain.tokens == tokens else { return }
        saved.bookings = bookings
        persist()
    }

    /// Yesterday is loaded again because coaches still edit it during the day.
    private func loadHistory(tokens: ArboxClient.Tokens) async throws {
        let yesterday = Day.today.adding(days: -1)
        let days = [yesterday] + missingHistory.filter { $0 != yesterday }
        defer { persist() }
        for day in days {
            let workout = try await arbox.workout(on: day, tokens: tokens)
            guard Keychain.tokens == tokens else { return }
            saved.workouts.removeAll { $0.day == day }
            saved.workouts.append(workout)
        }
        appLog.info("Loaded \(days.count) past days, oldest \(days.last!.description, privacy: .public), now holding \(self.saved.workouts.count) days")
    }

    func refreshWorkouts() async {
        guard let tokens = Keychain.tokens, !isRefreshing else { return }
        isRefreshing = true
        defer { isRefreshing = false }
        do {
            var fetched: [DayWorkout] = []
            for offset in 0...6 {
                fetched.append(try await arbox.workout(on: Day.today.adding(days: offset), tokens: tokens))
            }
            guard Keychain.tokens == tokens else { return }
            let recent = saved.workouts.filter { $0.day < .today && $0.day >= Day.today.adding(days: -Self.historyDays) }
            saved.workouts = recent + fetched
            saved.lastRefresh = Date()
            refreshError = nil
            persist()
            try await loadBookings(tokens: tokens)
            try await loadHistory(tokens: tokens)
        } catch is CancellationError {
            return
        } catch {
            if (error as? URLError)?.code == .cancelled { return }
            appLog.error("Refreshing Arbox workouts from \(Day.today.description, privacy: .public) failed: \(error, privacy: .public)")
            refreshError = error.localizedDescription
            if error as? ArboxError == .sessionExpired {
                Keychain.clear()
                isSignedIn = false
            }
        }
    }

    // MARK: Test reminders

    /// Tests from the past week up to today that have no result yet.
    var duePrompts: [TestPrompt] { prompts.filter { $0.day <= .today } }

    private var prompts: [TestPrompt] {
        TestPrompt.pending(in: visibleWorkouts.filter { $0.day >= Day.today.adding(days: -Self.promptDays) }, book: saved.book,
                           dismissed: saved.dismissedPrompts, start: saved.crossfitStart, bookings: saved.bookings)
    }

    func dismiss(_ prompt: TestPrompt) {
        saved.dismissedPrompts.insert(prompt.id)
        persist()
    }

    func openPrompt(id: String) {
        guard let prompt = prompts.first(where: { $0.id == id }) else {
            appLog.info("Reminder \(id, privacy: .public) opened, but its result is already logged or dismissed")
            return
        }
        form = EntryForm(prompt: prompt)
    }

    var reminderTime: Date {
        get { Day.today.date.addingTimeInterval(TimeInterval((saved.reminderMinutes - 12 * 60) * 60)) }
        set {
            let time = Calendar.current.dateComponents([.hour, .minute], from: newValue)
            saved.reminderMinutes = time.hour! * 60 + time.minute!
            persist()
        }
    }

    // MARK: Backup file

    var backup: Backup { Backup(book: saved.book, crossfitStart: saved.crossfitStart) }
    var backupName: String? { saved.backupName }

    func linkBackup(to url: URL) throws {
        link(bookmark: try BackupFile.bookmark(url), name: url.lastPathComponent)
    }

    func openBackup(_ url: URL) async throws {
        let (backup, bookmark) = try await BackupFile.shared.open(url)
        let added = saved.book.merge(backup.book)
        saved.crossfitStart = saved.crossfitStart ?? backup.crossfitStart
        appLog.info("Opened backup \(url.lastPathComponent, privacy: .public): \(backup.lifts.count) lifts, \(backup.benchmarks.count) benchmark results, \(added) new")
        link(bookmark: bookmark, name: url.lastPathComponent)
    }

    private func link(bookmark: Data, name: String) {
        saved.backupBookmark = bookmark
        saved.backupName = name
        writtenBackup = nil
        persist()
    }

    func unlinkBackup() {
        saved.backupBookmark = nil
        saved.backupName = nil
        writtenBackup = nil
        lastBackup = nil
        backupProblem = nil
        persist()
    }

    func writeBackup() {
        let backup = backup
        guard let bookmark = saved.backupBookmark, backup != writtenBackup else { return }
        writtenBackup = backup
        Task {
            do {
                let written = try await BackupFile.shared.write(backup.encoded(), to: bookmark)
                guard saved.backupBookmark == bookmark else { return }
                lastBackup = Date()
                backupProblem = nil
                appLog.info("Wrote \(backup.lifts.count) lifts and \(backup.benchmarks.count) benchmark results to \(written.name, privacy: .public)")
                if let fresh = written.bookmark {
                    saved.backupBookmark = fresh
                    saved.backupName = written.name
                    persist()
                }
            } catch {
                appLog.error("Writing \(backup.lifts.count) lifts to backup \(self.saved.backupName ?? "none", privacy: .public) failed: \(error, privacy: .public)")
                guard saved.backupBookmark == bookmark else { return }
                if writtenBackup == backup { writtenBackup = nil }
                backupProblem = "The file was not updated: \(error.localizedDescription)"
            }
        }
    }

    // MARK: Storage

    private func load() {
        guard FileManager.default.fileExists(atPath: file.path) else { return }
        do {
            saved = try JSONDecoder().decode(Saved.self, from: Data(contentsOf: file))
            appLog.info("Loaded \(self.saved.book.lifts.count) lifts and \(self.saved.book.benchmarks.count) benchmark results from \(self.file.path, privacy: .public)")
        } catch {
            let backup = file.deletingLastPathComponent().appending(path: "crossfitter-unreadable-\(Int(Date().timeIntervalSince1970)).json")
            appLog.fault("Could not read \(self.file.path, privacy: .public): \(error, privacy: .public). Moving it to \(backup.lastPathComponent, privacy: .public)")
            do {
                try FileManager.default.moveItem(at: file, to: backup)
                storageProblem = "Your saved log could not be read. It was kept as \(backup.lastPathComponent)."
            } catch {
                storageProblem = "Your saved log could not be read or set aside: \(error.localizedDescription)"
            }
        }
    }

    private func persist() {
        do {
            try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
            try JSONEncoder().encode(saved).write(to: file, options: .atomic)
            storageProblem = nil
        } catch {
            appLog.fault("Could not save \(self.saved.book.lifts.count) lifts and \(self.saved.book.benchmarks.count) benchmark results to \(self.file.path, privacy: .public): \(error, privacy: .public)")
            storageProblem = "Your last change was not saved: \(error.localizedDescription)"
        }
        writeBackup()
        WatchLink.shared.send(watchSnapshot)
        Reminders.schedule(prompts) { [saved] in (saved.bookings ?? []).reminderMinutes(on: $0, preferred: saved.reminderMinutes) }
    }

    var watchSnapshot: WatchSnapshot {
        WatchSnapshot(book: saved.book, workouts: visibleWorkouts.filter { $0.day >= .today }, receivedIDs: saved.receivedFromWatch,
                      crossfitStart: saved.crossfitStart)
    }
}

/// The entry being added or edited in the shared sheet.
enum EntryForm: Identifiable {
    case lift(LiftEntry, isNew: Bool)
    case benchmark(BenchmarkEntry, isNew: Bool)

    init(prompt: TestPrompt) {
        switch prompt.kind {
        case let .lift(lift, reps):
            self = .lift(LiftEntry(liftID: lift, reps: reps, kg: 0, day: prompt.day), isNew: true)
        case let .benchmark(id):
            self = .newBenchmark(id, day: prompt.day)
        }
    }

    static func newBenchmark(_ id: String, day: Day = .today) -> EntryForm {
        let kind = Benchmark.find(id)?.kind ?? .time
        return .benchmark(BenchmarkEntry(benchmarkID: id, score: Score(kind: kind, value: 0), day: day), isNew: true)
    }

    var id: UUID {
        switch self {
        case let .lift(entry, _): entry.id
        case let .benchmark(entry, _): entry.id
        }
    }
}
