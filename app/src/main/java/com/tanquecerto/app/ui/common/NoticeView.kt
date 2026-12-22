package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewNoticeBinding

/**
 * Aviso com a ação que resolve. Só aparece por [show], que exige a ação: não há aviso sem ela.
 * Para esconder, `isVisible = false`.
 */
class NoticeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val binding: ViewNoticeBinding

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_notice, this)
        binding = ViewNoticeBinding.bind(this)
        setBackgroundResource(R.drawable.bg_ds_notice)
        val padding = resources.getDimensionPixelSize(R.dimen.card_padding)
        setPadding(padding, padding, padding, padding)
        ViewCompat.setAccessibilityHeading(binding.noticeTitle, true)
        isVisible = false
    }

    fun show(title: CharSequence?, text: CharSequence, actionLabel: CharSequence, onAction: () -> Unit) {
        binding.noticeTitle.text = title
        binding.noticeTitle.isVisible = !title.isNullOrEmpty()
        binding.noticeText.text = text
        binding.noticeAction.text = actionLabel
        binding.noticeAction.setOnClickListener { onAction() }
        isVisible = true
    }
}
