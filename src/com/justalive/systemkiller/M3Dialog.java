package com.justalive.systemkiller;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class M3Dialog extends Dialog {

    public interface OnClickListener {
        void onClick();
    }

    public interface OnItemClickListener {
        void onItemClick(int which);
    }

    private final TextView titleView;
    private final TextView messageView;
    private final ScrollView itemsScroll;
    private final LinearLayout itemsView;
    private final LinearLayout buttonsView;
    private final Button positiveButton;
    private final Button negativeButton;

    public M3Dialog(Context context) {
        super(context);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_m3);
        titleView = findViewById(R.id.dlg_title);
        messageView = findViewById(R.id.dlg_message);
        itemsScroll = findViewById(R.id.dlg_items_scroll);
        itemsView = findViewById(R.id.dlg_items);
        buttonsView = findViewById(R.id.dlg_buttons);
        positiveButton = findViewById(R.id.dlg_positive);
        negativeButton = findViewById(R.id.dlg_negative);
        positiveButton.setVisibility(View.GONE);
        negativeButton.setVisibility(View.GONE);
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        setCanceledOnTouchOutside(true);
    }

    public M3Dialog title(CharSequence text) {
        titleView.setText(text);
        titleView.setVisibility(View.VISIBLE);
        return this;
    }

    public M3Dialog message(CharSequence text) {
        if (text == null) {
            messageView.setVisibility(View.GONE);
            return this;
        }
        messageView.setText(text);
        messageView.setVisibility(View.VISIBLE);
        return this;
    }

    public M3Dialog positive(CharSequence text, OnClickListener listener) {
        buttonsView.setVisibility(View.VISIBLE);
        positiveButton.setVisibility(View.VISIBLE);
        positiveButton.setText(text);
        positiveButton.setOnClickListener(v -> {
            dismiss();
            if (listener != null) {
                listener.onClick();
            }
        });
        return this;
    }

    public M3Dialog negative(CharSequence text, OnClickListener listener) {
        buttonsView.setVisibility(View.VISIBLE);
        negativeButton.setVisibility(View.VISIBLE);
        negativeButton.setText(text);
        negativeButton.setOnClickListener(v -> {
            dismiss();
            if (listener != null) {
                listener.onClick();
            }
        });
        return this;
    }

    public M3Dialog items(String[] values, OnItemClickListener listener) {
        LayoutInflater inflater = LayoutInflater.from(getContext());
        itemsView.removeAllViews();
        for (int i = 0; i < values.length; i++) {
            final int which = i;
            TextView item = (TextView) inflater.inflate(R.layout.dialog_m3_item, itemsView, false);
            item.setText(values[i]);
            item.setOnClickListener(v -> {
                dismiss();
                if (listener != null) {
                    listener.onItemClick(which);
                }
            });
            itemsView.addView(item);
        }
        itemsScroll.getLayoutParams().height = values.length > 8
                ? (int) (getContext().getResources().getDisplayMetrics().heightPixels * 0.5f)
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        return this;
    }

    public M3Dialog content(View view) {
        itemsView.addView(view);
        itemsScroll.getLayoutParams().height = (int)
                (getContext().getResources().getDisplayMetrics().heightPixels * 0.6f);
        return this;
    }

    @Override
    public void show() {
        super.show();
        Window window = getWindow();
        if (window != null) {
            DisplayMetrics metrics = getContext().getResources().getDisplayMetrics();
            window.setLayout((int) (metrics.widthPixels * 0.92f), WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
    }
}
