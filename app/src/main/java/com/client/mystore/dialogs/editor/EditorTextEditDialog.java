package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.text.InputType;

import com.client.mystore.R;
import com.client.mystore.models.editor.TextElement;
import com.client.mystore.utils.FormInputDecorator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Multiline Arabic/French text editor dialog for {@link TextElement}.
 */
public final class EditorTextEditDialog {

    public interface OnTextSavedListener {
        void onTextSaved(String newText);
    }

    private EditorTextEditDialog() {
    }

    public static void show(Context context, TextElement element, OnTextSavedListener listener) {
        FormInputDecorator.LabeledInput field = FormInputDecorator.createLabeledInput(
                context,
                R.drawable.ic_edit,
                "محتوى النص",
                "أدخل النص (عربي / فرنسي)...",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.editText.setMinLines(3);
        field.editText.setMaxLines(8);
        field.editText.setText(element.getText());
        field.editText.setSelection(field.editText.getText().length());

        new MaterialAlertDialogBuilder(context)
                .setTitle("تعديل النص")
                .setView(field.container)
                .setPositiveButton("حفظ", (d, w) -> {
                    if (listener != null) listener.onTextSaved(field.editText.getText().toString());
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
