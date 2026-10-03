import Foundation

struct CalculatorState: Codable {
    var expression: String
    var history: [CalculationHistoryItem]
    var memoryValue: Double
    var lastResult: Double?
    var errorMessage: String?
}

