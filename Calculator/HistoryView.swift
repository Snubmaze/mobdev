import SwiftUI

struct HistoryView: View {

    let history: [CalculationHistoryItem]
    let onSelect: (CalculationHistoryItem) -> Void

    var body: some View {
        List(history.reversed()) { item in
            Button {
                onSelect(item)
            } label: {
                HStack {
                    Text(item.expression)

                    Spacer()

                    Text("= \(item.result)")
                }
            }
        }
        .navigationTitle("История")
    }
}
