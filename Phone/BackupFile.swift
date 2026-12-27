import CrossfitterCore
import Foundation
import SwiftUI
import UniformTypeIdentifiers

/// Reads and overwrites the file the user picked in Files, one write at a time.
actor BackupFile {
    static let shared = BackupFile()

    struct Written: Sendable {
        /// Replaces the stored bookmark when the file was moved or renamed.
        let bookmark: Data?
        let name: String
    }

    func write(_ data: Data, to bookmark: Data) throws -> Written {
        var isStale = false
        let url = try URL(resolvingBookmarkData: bookmark, bookmarkDataIsStale: &isStale)
        return try Self.access(url) {
            try Self.coordinate { coordinator, error in
                var result = Result<Void, Error>.success(())
                coordinator.coordinate(writingItemAt: url, options: .forReplacing, error: error) { url in
                    result = Result { try data.write(to: url) }
                }
                return result
            }
            return Written(bookmark: isStale ? try url.bookmarkData() : nil, name: url.lastPathComponent)
        }
    }

    func open(_ url: URL) throws -> (backup: Backup, bookmark: Data) {
        try Self.access(url) {
            var data = Data()
            try Self.coordinate { coordinator, error in
                var result = Result<Void, Error>.success(())
                coordinator.coordinate(readingItemAt: url, error: error) { url in
                    result = Result { data = try Data(contentsOf: url) }
                }
                return result
            }
            return (try Backup(encoded: data), try url.bookmarkData())
        }
    }

    static func bookmark(_ url: URL) throws -> Data { try access(url) { try url.bookmarkData() } }

    private static func access<T>(_ url: URL, _ body: () throws -> T) rethrows -> T {
        let isScoped = url.startAccessingSecurityScopedResource()
        defer { if isScoped { url.stopAccessingSecurityScopedResource() } }
        return try body()
    }

    private static func coordinate(_ body: (NSFileCoordinator, NSErrorPointer) -> Result<Void, Error>) throws {
        var error: NSError?
        let result = body(NSFileCoordinator(), &error)
        if let error { throw error }
        try result.get()
    }
}

struct BackupDocument: FileDocument {
    static let readableContentTypes = [UTType.json]
    let data: Data

    init(data: Data) { self.data = data }
    init(configuration: ReadConfiguration) throws { data = configuration.file.regularFileContents ?? Data() }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper { FileWrapper(regularFileWithContents: data) }
}
