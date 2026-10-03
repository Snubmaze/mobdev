import Foundation

struct CalculationHistoryItem: Identifiable, Codable, Equatable {
    let id: UUID
    let expression: String
    let result: String

    init(expression: String, result: String) {
        self.id = UUID()
        self.expression = expression
        self.result = result
    }
}
