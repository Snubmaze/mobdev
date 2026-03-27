package ru.snubmaze.calculatorapp

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import kotlin.collections.iterator

class MainActivity : AppCompatActivity() {

    data class CalculatorState(
        val firstNumber: Double? = null,
        val operator: String? = null,
        val currentInput: String = "0",
        val isEnteringSecond: Boolean = false,
        val justCalculated: Boolean = false
    )

    private var state = CalculatorState()

    private lateinit var tvDisplay: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        tvDisplay = findViewById(R.id.tvDisplay)

        val digitButtons = mapOf(
            R.id.btn0 to "0",
            R.id.btn1 to "1",
            R.id.btn2 to "2",
            R.id.btn3 to "3",
            R.id.btn4 to "4",
            R.id.btn5 to "5",
            R.id.btn6 to "6",
            R.id.btn7 to "7",
            R.id.btn8 to "8",
            R.id.btn9 to "9",
        )

        for ((id, digit) in digitButtons) {
            findViewById<Button>(id).setOnClickListener { onDigit(digit) }
        }

        findViewById<Button>(R.id.btnAdd).setOnClickListener { onOperator("+") }
        findViewById<Button>(R.id.btnSubtract).setOnClickListener { onOperator("-") }
        findViewById<Button>(R.id.btnPercent).setOnClickListener { onOperator("%") }
        findViewById<Button>(R.id.btnDivide).setOnClickListener { onOperator("÷") }
        findViewById<Button>(R.id.btnMultiply).setOnClickListener { onOperator("×") }

        findViewById<Button>(R.id.btnEquals).setOnClickListener { onEquals() }
        findViewById<Button>(R.id.btnClear).setOnClickListener { onClear() }
        findViewById<Button>(R.id.btnBackspace).setOnClickListener { onBackspace() }
        findViewById<Button>(R.id.btnDot).setOnClickListener { onDot() }

        render()
    }

    private fun onDigit(digit: String) {
        state = when {
            state.justCalculated -> {
                CalculatorState(currentInput = digit)
            }

            state.operator != null && !state.isEnteringSecond -> {
                state.copy(
                    currentInput = digit,
                    isEnteringSecond = true
                )
            }

            else -> {
                val newInput =
                    if (state.currentInput == "0") digit
                    else state.currentInput + digit

                state.copy(currentInput = newInput)
            }
        }

        render()
    }

    private fun onDot() {
        if (state.currentInput.contains(".")) return

        state = when {
            state.justCalculated -> {
                CalculatorState(currentInput = "0.")
            }

            state.operator != null && !state.isEnteringSecond -> {
                state.copy(
                    currentInput = "0.",
                    isEnteringSecond = true
                )
            }

            else -> state.copy(currentInput = state.currentInput + ".")
        }

        render()
    }

    private fun onOperator(op: String) {
        state = when {
            // If second number exists → calculate first
            state.operator != null && state.isEnteringSecond -> {
                val result = calculate() ?: return
                CalculatorState(
                    firstNumber = result,
                    operator = op,
                    currentInput = "0",
                    isEnteringSecond = false
                )
            }

            else -> {
                state.copy(
                    firstNumber = state.currentInput.toDoubleOrNull() ?: 0.0,
                    operator = op,
                    isEnteringSecond = false,
                    justCalculated = false
                )
            }
        }

        render()
    }

    private fun onEquals() {
        if (state.operator == null) return
        if (!state.isEnteringSecond) return

        val result = calculate() ?: return

        state = CalculatorState(
            currentInput = formatResult(result),
            justCalculated = true
        )

        render()
    }

    private fun onBackspace() {
        if (state.justCalculated) {
            onClear()
            return
        }

        val newInput =
            if (state.currentInput.length <= 1) "0"
            else state.currentInput.dropLast(1)

        state = state.copy(currentInput = newInput)

        render()
    }

    private fun onClear() {
        state = CalculatorState()
        render()
    }

    private fun calculate(): Double? {
        val a = state.firstNumber ?: return null
        val b = state.currentInput.toDoubleOrNull() ?: return null

        val result = when (state.operator) {
            "+" -> a + b
            "-" -> a - b
            "×", "*" -> a * b
            "÷" -> {
                if (b == 0.0) {
                    showError()
                    return null
                }
                a / b
            }
            "%" -> {
                if (b == 0.0) {
                    showError()
                    return null
                }
                a % b
            }
            else -> return null
        }

        return result
    }

    private fun showError() {
        tvDisplay.text = "Error"
        state = CalculatorState()
    }

    private fun formatResult(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            value.toString()
        }
    }

    private fun render() {
        tvDisplay.text = render(state)
    }

    private fun render(state: CalculatorState): String {
        val op = state.operator
        val first = state.firstNumber

        return when {
            op == null -> state.currentInput

            !state.isEnteringSecond -> {
                "${formatResult(first ?: 0.0)} $op"
            }

            else -> {
                "${formatResult(first ?: 0.0)} $op ${state.currentInput}"
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDouble("firstNumber", state.firstNumber ?: Double.NaN)
        outState.putString("operator", state.operator)
        outState.putString("currentInput", state.currentInput)
        outState.putBoolean("isEnteringSecond", state.isEnteringSecond)
        outState.putBoolean("justCalculated", state.justCalculated)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val firstNumber = savedInstanceState.getDouble("firstNumber")
        state = CalculatorState(
            firstNumber = if (firstNumber.isNaN()) null else firstNumber,
            operator = savedInstanceState.getString("operator"),
            currentInput = savedInstanceState.getString("currentInput", "0"),
            isEnteringSecond = savedInstanceState.getBoolean("isEnteringSecond"),
            justCalculated = savedInstanceState.getBoolean("justCalculated")
        )
        render()
    }
}