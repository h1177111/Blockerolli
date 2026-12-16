package com.example.blocker

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.text.InputFilter
import android.text.InputType
import android.view.ActionMode
import android.view.DragEvent
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText

@SuppressLint("AppCompatCustomView")
class NoPasteEditText(context: Context) : EditText(context) {
    init {
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        typeface = Typeface.MONOSPACE
        isLongClickable = false
        isContextClickable = false

        val noMenu = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?) = false
            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?) = false
            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?) = false
            override fun onDestroyActionMode(mode: ActionMode?) {}
        }
        customSelectionActionModeCallback = noMenu
        if (Build.VERSION.SDK_INT >= 23) {
            customInsertionActionModeCallback = noMenu
        }
        if (Build.VERSION.SDK_INT >= 26) {
            importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO
        }

        filters = arrayOf(InputFilter { source, start, end, _, _, _ ->
            if (end - start > 1) "" else null
        })
    }

    override fun onTextContextMenuItem(id: Int): Boolean {
        if (id == android.R.id.paste || id == android.R.id.pasteAsPlainText) {
            return true
        }
        return super.onTextContextMenuItem(id)
    }

    override fun onDragEvent(event: DragEvent?): Boolean = false
}
