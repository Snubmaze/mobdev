import SwiftUI

struct ContentView: View {
    @State private var expression = ""
    @State private var errorMessage: String?
    @State private var lastResult: Double?
    @State private var justCalculated = false

    @State private var history: [CalculationHistoryItem] = []

    @State private var memoryValue: Double = 0

    private let engine = CalculatorEngine()

    private let stateKey = "calculatorState"

    func saveState() {
        let state = CalculatorState(
            expression: expression,
            history: history,
            memoryValue: memoryValue,
            lastResult: lastResult,
            errorMessage: errorMessage
        )

        guard let data = try? JSONEncoder().encode(state) else {
            return
        }

        UserDefaults.standard.set(data, forKey: stateKey)
    }

    func loadState() {
        guard let data = UserDefaults.standard.data(forKey: stateKey) else {
            return
        }

        guard let state = try? JSONDecoder().decode(
            CalculatorState.self,
            from: data
        ) else {
            return
        }

        expression = state.expression
        history = state.history
        memoryValue = state.memoryValue
        lastResult = state.lastResult
        errorMessage = state.errorMessage

        justCalculated = false
    }

    func formatResult(_ value: Double) -> String {
        if value == value.rounded() {
            return String(Int(value))
        }

        return String(value)
    }

    func currentMemoryValue() -> Double? {
        return Double(expression)
    }

    func memoryClear() {
        memoryValue = 0
    }

    func memoryAdd() {
        guard let value = currentMemoryValue() else {
            return
        }

        memoryValue += value
    }

    func memorySubtract() {
        guard let value = currentMemoryValue() else {
            return
        }

        memoryValue -= value
    }

    func memoryRecall() {
        expression = formatResult(memoryValue)
        errorMessage = nil
        justCalculated = true
    }

    func calculate() {
        let rawExpression = expression

        do {
            let result = try engine.evaluate(expression)
            let formattedResult = formatResult(result)

            let historyItem = CalculationHistoryItem(
                expression: rawExpression,
                result: formattedResult
            )

            history.append(historyItem)

            if history.count > 10 {
                history.removeFirst()
            }

            lastResult = result
            expression = formattedResult
            errorMessage = nil
            justCalculated = true

        } catch let error as CalculatotError {
            errorMessage = error.message
            justCalculated = false

        } catch {
            errorMessage = "Неизвестная ошибка"
            justCalculated = false
        }
    }

    func applyPercent() {
        guard !expression.isEmpty else {
            return
        }

        errorMessage = nil
        justCalculated = false

        var index = expression.endIndex

        while index > expression.startIndex {
            let previous = expression.index(before: index)
            let char = expression[previous]

            if char.isNumber || char == "." {
                index = previous
            } else {
                break
            }
        }

        guard index < expression.endIndex else {
            return
        }

        let numberString = String(expression[index..<expression.endIndex])

        guard let number = Double(numberString) else {
            return
        }

        let percentValue = number / 100
        let formatted = formatResult(percentValue)

        expression.replaceSubrange(
            index..<expression.endIndex,
            with: formatted
        )
    }

    func switchSign() {
        guard !expression.isEmpty else {
            return
        }

        errorMessage = nil
        justCalculated = false

        if expression.hasSuffix(")") {
            if let openIndex = expression.lastIndex(of: "(") {
                let insideStart = expression.index(after: openIndex)
                let inside = String(
                    expression[
                        insideStart..<expression.index(before: expression.endIndex)
                    ]
                )

                if inside.hasPrefix("-") {
                    let positive = String(inside.dropFirst())

                    expression.replaceSubrange(
                        openIndex..<expression.endIndex,
                        with: positive
                    )

                    return
                }
            }
        }

        var index = expression.endIndex

        while index > expression.startIndex {
            let previous = expression.index(before: index)
            let char = expression[previous]

            if char.isNumber || char == "." {
                index = previous
            } else {
                break
            }
        }

        guard index < expression.endIndex else {
            return
        }

        let number = String(expression[index..<expression.endIndex])

        expression.replaceSubrange(
            index..<expression.endIndex,
            with: "(-\(number))"
        )
    }

    func deleteLast() {
        guard !expression.isEmpty else {
            return
        }

        expression.removeLast()
        errorMessage = nil
        justCalculated = false
    }

    func input(_ digit: String) {
        if errorMessage != nil {
            expression = ""
            errorMessage = nil
            justCalculated = false
        }

        if justCalculated {
            if digit.first?.isNumber == true || digit == "(" {
                expression = ""
            }

            justCalculated = false
        }

        expression += digit
    }

    func clear() {
        lastResult = nil
        expression = ""
        errorMessage = nil
        justCalculated = false
    }

    func selectHistoryItem(_ item: CalculationHistoryItem) {
        expression = item.expression
        errorMessage = nil
        justCalculated = false
    }

    @Environment(\.verticalSizeClass) private var verticalSizeClass

    private var isLandscape: Bool {
        verticalSizeClass == .compact
    }

    @ViewBuilder
    func calculatorButton(
        _ title: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Text(title)
                .font(isLandscape ? .callout : .title2)
                .frame(
                    maxWidth: .infinity,
                    minHeight: isLandscape ? 30 : 64
                )
                .background(.gray.opacity(0.15))
                .clipShape(
                    RoundedRectangle(
                        cornerRadius: isLandscape ? 10 : 16
                    )
                )
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: isLandscape ? 4 : 16) {

                if !isLandscape {
                    Spacer()
                }

                Text(
                    errorMessage
                        ?? (expression.isEmpty ? "0" : expression)
                )
                .font(
                    .system(
                        size: isLandscape ? 28 : 52,
                        weight: .light
                    )
                )
                .frame(maxWidth: .infinity, alignment: .trailing)
                .lineLimit(1)
                .minimumScaleFactor(0.4)
                .padding(.horizontal)
                .padding(.vertical, isLandscape ? 0 : 8)

                HStack(spacing: isLandscape ? 4 : 12) {
                    calculatorButton("MC") { memoryClear() }
                    calculatorButton("MR") { memoryRecall() }
                    calculatorButton("M+") { memoryAdd() }
                    calculatorButton("M−") { memorySubtract() }
                }

                VStack(spacing: isLandscape ? 4 : 12) {
                    HStack(spacing: isLandscape ? 4 : 12) {
                        calculatorButton("C") { clear() }
                        calculatorButton("±") { switchSign() }
                        calculatorButton("%") { applyPercent() }
                        calculatorButton("÷") { input("÷") }
                    }

                    HStack(spacing: isLandscape ? 4 : 12) {
                        calculatorButton("7") { input("7") }
                        calculatorButton("8") { input("8") }
                        calculatorButton("9") { input("9") }
                        calculatorButton("×") { input("×") }
                    }

                    HStack(spacing: isLandscape ? 4 : 12) {
                        calculatorButton("4") { input("4") }
                        calculatorButton("5") { input("5") }
                        calculatorButton("6") { input("6") }
                        calculatorButton("-") { input("-") }
                    }

                    HStack(spacing: isLandscape ? 4 : 12) {
                        calculatorButton("1") { input("1") }
                        calculatorButton("2") { input("2") }
                        calculatorButton("3") { input("3") }
                        calculatorButton("+") { input("+") }
                    }

                    HStack(spacing: isLandscape ? 4 : 12) {
                        calculatorButton("(") { input("(") }
                        calculatorButton("0") { input("0") }
                        calculatorButton(".") { input(".") }
                        calculatorButton(")") { input(")") }
                    }

                    HStack(spacing: isLandscape ? 4 : 12) {
                        calculatorButton("⌫") { deleteLast() }
                        calculatorButton("=") { calculate() }
                    }
                }
            }
            .padding(isLandscape ? 4 : 16)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    NavigationLink {
                        HistoryView(
                            history: history,
                            onSelect: { item in selectHistoryItem(item) }
                        )
                    } label: {
                        Image(systemName: "clock.arrow.circlepath")
                    }
                }
            }
            .onAppear {
                loadState()
            }
            .onChange(of: expression) {
                saveState()
            }
            .onChange(of: history) {
                saveState()
            }
            .onChange(of: memoryValue) {
                saveState()
            }
            .onChange(of: lastResult) {
                saveState()
            }
            .onChange(of: errorMessage) {
                saveState()
            }
        }
    }
}

#Preview {
    ContentView()
}
