import CrossfitterCore
import SwiftUI

struct ExperienceView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var date = AppModel.shared.crossfitStart?.date ?? Date()

    var body: some View {
        NavigationStack {
            Form {
                DatePicker("Started", selection: $date, in: ...Date(), displayedComponents: .date)
                    .datePickerStyle(.wheel)
                    .labelsHidden()
                Text("Your group in each workout is picked from this date, using the months or years your coach writes next to it.")
                    .font(.footnote).foregroundStyle(.secondary)
                if model.crossfitStart != nil {
                    Button("Remove date", role: .destructive) { model.crossfitStart = nil; dismiss() }
                }
            }
            .navigationTitle("Started CrossFit")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button("Save") { model.crossfitStart = Day(date); dismiss() } }
            }
        }
    }
}
