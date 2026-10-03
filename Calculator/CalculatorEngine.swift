import Foundation

enum CalculatotError: Error {
    case emptyExpression
    case invalidExpression
    case divisionByZero
    case mismatchedBrackets
    
    var message: String {
        switch self {
        case .emptyExpression:
            return "Введите выражение"
            
        case .invalidExpression:
            return "Неверное выражение"
            
        case .divisionByZero:
            return "Не определено"
            
        case .mismatchedBrackets:
            return "Неверные скобки"
        }
    }
}

struct CalculatorEngine {
    private func validate(_ expression: String) throws {
        let characters = Array(expression)
        let operators: Set<Character> = ["+", "-", "×", "÷"]

        for index in 1..<characters.count {
            let current = characters[index]
            let previous = characters[index - 1]

            if operators.contains(current) && operators.contains(previous) {
                throw CalculatotError.invalidExpression
            }
        }

        if let last = characters.last, operators.contains(last) {
            throw CalculatotError.invalidExpression
        }
    }
    
    func evaluate(_ expression: String) throws -> Double {
        if expression.isEmpty {
            throw CalculatotError.emptyExpression
        }

        try validate(expression)

        var parser = Parser(expression: expression)

        let result = try parser.parseExpression()

        guard parser.isAtEnd else {
            throw CalculatotError.invalidExpression
        }

        return result
    }
}

struct Parser {
    let characters: [Character]
    var pointer = 0
    
    init(expression: String) {
        characters = Array(expression)
    }
    
    var isAtEnd: Bool {
        return pointer == characters.count
    }
    
    mutating func parseExpression() throws -> Double {
        var result = try parseTerm()
        
        while !isAtEnd {
            let operation = characters[pointer]
            
            guard operation == "+" || operation == "-" else {
                break
            }
            
            pointer += 1
            
            let rightValue = try parseTerm()
            
            if operation == "+" {
                result += rightValue
            } else {
                result -= rightValue
            }
        }
        
        return result
    }
    
    mutating func parseTerm() throws -> Double {
        var result = try parsePrimary()
        
        while !isAtEnd {
            let operation = characters[pointer]
            
            guard operation == "×" || operation == "÷" else {
                break
            }
            
            pointer += 1
            
            let rightNumber = try parsePrimary()
            
            if operation == "×" {
                result *= rightNumber
            } else {
                guard rightNumber != 0 else {
                    throw CalculatotError.divisionByZero
                }
                
                result /= rightNumber
            }
        }
        
        return result
    }
    
    mutating func parsePrimary() throws -> Double {
        guard !isAtEnd else {
            throw CalculatotError.invalidExpression
        }

        if characters[pointer] == "-" {
            pointer += 1

            let value = try parsePrimary()

            return -value
        }

        if characters[pointer] == "(" {
            pointer += 1

            let result = try parseExpression()

            guard !isAtEnd && characters[pointer] == ")" else {
                throw CalculatotError.mismatchedBrackets
            }

            pointer += 1

            return result
        }

        return try parseNumber()
    }
    
    mutating func parseNumber() throws -> Double {
        let start = pointer
        
        while !isAtEnd && (characters[pointer].isNumber || characters[pointer] == ".") {
            pointer += 1
        }
        
        guard start != pointer else {
            throw CalculatotError.invalidExpression
        }
        
        let numberString = String(characters[start..<pointer])
        
        guard let number = Double(numberString) else {
            throw CalculatotError.invalidExpression
        }
        
        return number
    }
    
    
}
