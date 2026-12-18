package com.autoflow.moneymanager.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.autoflow.moneymanager.util.AmountFormatter

class CommaAmountVisualTransformation(private val currencyIso: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        val useIndian = AmountFormatter.isIndianGrouping(currencyIso)
        val out = StringBuilder(raw.length + 8)
        val origToTrans = IntArray(raw.length + 1)
        val transToOrigList = mutableListOf<Int>()

        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            when {
                c.isDigit() -> {
                    val start = i
                    while (i < raw.length && raw[i].isDigit()) i++
                    val intLen = i - start
                    for (k in start until i) {
                        val remainingRight = i - k // how many digits remain from k..i-1 inclusive
                        val needComma = if (k > start) {
                            if (!useIndian) {
                                remainingRight % 3 == 0
                            } else {
                                remainingRight == 3 || (remainingRight > 3 && (remainingRight - 3) % 2 == 0)
                            }
                        } else false

                        if (needComma) {
                            transToOrigList.add(k)
                            out.append(',')
                        }
                        origToTrans[k] = out.length
                        transToOrigList.add(k)
                        out.append(raw[k])
                    }
                    if (intLen > 0 && i < raw.length && raw[i] == '.') {
                        origToTrans[i] = out.length
                        transToOrigList.add(i)
                        out.append('.')
                        i++
                        while (i < raw.length && raw[i].isDigit()) {
                            origToTrans[i] = out.length
                            transToOrigList.add(i)
                            out.append(raw[i])
                            i++
                        }
                    }
                }
                c == '.' -> {
                    origToTrans[i] = out.length
                    transToOrigList.add(i)
                    out.append('.')
                    i++
                    while (i < raw.length && raw[i].isDigit()) {
                        origToTrans[i] = out.length
                        transToOrigList.add(i)
                        out.append(raw[i])
                        i++
                    }
                }
                else -> {
                    origToTrans[i] = out.length
                    transToOrigList.add(i)
                    out.append(c)
                    i++
                }
            }
        }
        origToTrans[raw.length] = out.length
        transToOrigList.add(raw.length)

        val transToOrig = transToOrigList.toIntArray()
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToTrans[offset.coerceIn(0, origToTrans.lastIndex)]

            override fun transformedToOriginal(offset: Int): Int =
                transToOrig[offset.coerceIn(0, transToOrig.lastIndex)]
        }
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}
