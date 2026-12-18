package com.gestaobem.hy300remoto.kotlin

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class HostDialog(
  activity: Activity,
  private val currentHost: String,
  private val onSave: (String) -> String?,
) : Dialog(activity) {
  private lateinit var input: EditText
  private lateinit var errorView: TextView

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val density = context.resources.displayMetrics.density

    fun dp(value: Int): Int = (value * density).toInt()
    val root =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(SURFACE)
        setPadding(dp(18), dp(16), dp(18), dp(12))
      }
    val title =
      TextView(context).apply {
        text = "Host do projetor"
        setTextColor(INK_DIM)
        textSize = 12f
        setTypeface(typeface, Typeface.BOLD)
      }
    input =
      EditText(context).apply {
        setText(currentHost)
        setSelection(currentHost.length)
        setSingleLine(true)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        setTextColor(INK)
        setHintTextColor(INK_DIM)
        setBackgroundColor(SURFACE_KEY)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        typeface = Typeface.MONOSPACE
        textSize = 16f
        setOnEditorActionListener { _, _, _ ->
          attemptSave()
          true
        }
      }
    errorView =
      TextView(context).apply {
        setTextColor(WARN)
        textSize = 12f
        visibility = View.GONE
      }
    val buttons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    val cancel =
      TextView(context).apply {
        text = "Cancelar"
        setTextColor(INK_DIM)
        textSize = 14f
        gravity = android.view.Gravity.CENTER
        setPadding(dp(8), dp(12), dp(8), dp(12))
        setOnClickListener { dismiss() }
      }
    val save =
      Button(context).apply {
        text = "Salvar"
        textSize = 14f
        setTextColor(ACCENT_INK)
        backgroundTintList = ColorStateList.valueOf(ACCENT)
        setOnClickListener { attemptSave() }
      }
    buttons.addView(cancel, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    buttons.addView(save, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    root.addView(title)
    root.addView(input, matchWidthWithTopMargin(dp(6)))
    root.addView(errorView, matchWidthWithTopMargin(dp(6)))
    root.addView(buttons, matchWidthWithTopMargin(dp(10)))
    setContentView(root)
    window?.setBackgroundDrawable(ColorDrawable(SURFACE))
    window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    input.requestFocus()
  }

  private fun matchWidthWithTopMargin(margin: Int): LinearLayout.LayoutParams =
    LinearLayout
      .LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
      ).apply { topMargin = margin }

  private fun attemptSave() {
    val error = onSave(input.text.toString())
    if (error != null) {
      errorView.text = error
      errorView.visibility = View.VISIBLE
      return
    }
    dismiss()
  }
}
