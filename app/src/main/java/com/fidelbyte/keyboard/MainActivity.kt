package com.fidelbyte.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        val padHorizontal = (20 * density).toInt()
        val padTop = (48 * density).toInt()
        val itemSpacing = (12 * density).toInt()

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padHorizontal, padTop, padHorizontal, padHorizontal)
        }

        fun createTextView(text: String, sizeSp: Float): TextView {
            return TextView(this).apply {
                this.text = text
                textSize = sizeSp
                setPadding(0, 0, 0, itemSpacing)
            }
        }

        fun createButton(label: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                setOnClickListener { onClick() }
            }
        }

        rootLayout.addView(createTextView("FidelByte", 30f))
        rootLayout.addView(createTextView("Amharic (Ge’ez) and English keyboard", 16f))

        rootLayout.addView(createButton("1. Enable FidelByte") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })

        rootLayout.addView(createButton("2. Switch to FidelByte") {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        })

        val testInput = EditText(this).apply {
            hint = "3. Tap here to try the keyboard"
        }
        rootLayout.addView(testInput)

        setContentView(rootLayout)
    }
}
