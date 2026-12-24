package com.icechen1.notable.library.utils;

import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.database.Cursor;
import android.graphics.Color;
import android.os.Bundle;
import androidx.recyclerview.widget.RecyclerView;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.icechen1.notable.library.R;

import java.util.Date;

import static humanize.Humanize.naturalTime;

public class NotificationAdapter extends CursorRecyclerViewAdapter<RecyclerView.ViewHolder, Cursor> {
    private Context mContext;
    private int mSelectedColor;
    private RestoreListener mRestoreListener;

    public interface RestoreListener {
        void onRestore(int id);
    }

    public void setRestoreListener(RestoreListener listener) {
        mRestoreListener = listener;
    }

    public class ViewHolder extends RecyclerView.ViewHolder {

        public final TextView mTitle;
        public final TextView mSubTitle;
        public final TextView mAlarm;
        private final TextView mDate;
        private final TextView mRestore;
        private final TextView mPinned;
        private final RelativeLayout mLayout;
        private final ImageView mIcon;

        public Integer mId;
        public Boolean mDismissed;

        public ViewHolder(View itemView) {
            super(itemView);

            mLayout = (RelativeLayout) itemView.findViewById(R.id.layout);
            mTitle = (TextView) itemView.findViewById(R.id.title);
            mIcon = (ImageView) itemView.findViewById(R.id.icon);
            mSubTitle = (TextView) itemView.findViewById(R.id.subtitle);
            mAlarm = (TextView) itemView.findViewById(R.id.alarm);
            mDate = (TextView) itemView.findViewById(R.id.date);
            mRestore = (TextView) itemView.findViewById(R.id.restore);
            mPinned = (TextView) itemView.findViewById(R.id.pinned);
        }
    }

    public NotificationAdapter(Context context,Cursor cursor){
        super(context, cursor);
        mContext = context;
        Resources.Theme themes = context.getTheme();
        TypedValue storedValueInTheme = new TypedValue();
        if (themes.resolveAttribute(R.attr.selected, storedValueInTheme, true)) {
           mSelectedColor = storedValueInTheme.data;
        } else {
           mSelectedColor = Color.LTGRAY;
        }
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, final Cursor cursor) {
        final ViewHolder vh = (ViewHolder) holder;
        final int position = cursor.getPosition();
        final int id = cursor.getInt(0);
        final boolean dismissed = (cursor.getInt(6) == 1);
        final boolean pinned = cursor.getInt(7) == 1;
        final long alarm = cursor.getLong(5);

        String title = cursor.isNull(1) ? "" : cursor.getString(1);
        String longText = cursor.isNull(2) ? "" : cursor.getString(2);
        vh.mTitle.setText(title);
        vh.mSubTitle.setText(longText);
        vh.mDate.setText(String.valueOf(naturalTime(new Date(cursor.getLong(3)))));
        vh.mId = id;
        vh.mDismissed = dismissed;
        vh.mPinned.setVisibility(pinned ? View.VISIBLE : View.GONE);
        String icon = cursor.isNull(4) ? null : cursor.getString(4);

        int iconRes;
        if (NotificationItem.CHECKMARK_GREEN.equals(icon)) {
            iconRes = R.drawable.ic_checkmark_green;
        } else if (NotificationItem.CHECKMARK_ORANGE.equals(icon)) {
            iconRes = R.drawable.ic_checkmark_orange;
        } else if (NotificationItem.CHECKMARK_RED.equals(icon)) {
            iconRes = R.drawable.ic_checkmark_red;
        } else {
            iconRes = R.drawable.ic_checkmark_blue;
        }
        vh.mIcon.setImageDrawable(mContext.getResources().getDrawable(iconRes));

        if(alarm > 0){
            vh.mAlarm.setText(String.valueOf(naturalTime(new Date(alarm))));
            vh.mAlarm.setVisibility(View.VISIBLE);
        } else {
            vh.mAlarm.setText(mContext.getResources().getString(R.string.not_set));
            vh.mAlarm.setVisibility(View.INVISIBLE);
        }

        if(dismissed){
            vh.mLayout.setBackgroundColor(mSelectedColor);
            vh.mLayout.setOnClickListener(null);
            vh.mRestore.setVisibility(View.VISIBLE);
            vh.mRestore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mRestoreListener != null) {
                        mRestoreListener.onRestore(id);
                    }
                }
            });
        }
        else
        {
            vh.mRestore.setVisibility(View.GONE);
            vh.mRestore.setOnClickListener(null);
            vh.mLayout.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(mContext, com.icechen1.notable.library.DetailActivity_.class);
                    Bundle iBundle = new Bundle();
                    iBundle.putInt("id", id);
                    i.putExtras(iBundle);
                    mContext.startActivity(i);
                }
            });
            vh.mLayout.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(final ViewGroup parent, final int viewType) {
        final View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_notification_item, parent, false);
        /*if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {

                    return false;

                }
            });
        }*/
        return new ViewHolder(view);
    }

    public void refreshCursor(Cursor c) {
        changeCursor(c);
    }

}