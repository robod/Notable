package com.icechen1.notable.library.utils

import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.database.Cursor
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.icechen1.notable.library.DetailActivity
import com.icechen1.notable.library.R
import humanize.Humanize.naturalTime
import java.util.Date

class NotificationAdapter(private val mContext: Context, cursor: Cursor) :
    CursorRecyclerViewAdapter<RecyclerView.ViewHolder, Cursor>(mContext, cursor) {

    private var mSelectedColor: Int = 0
    private var mRestoreListener: RestoreListener? = null

    interface RestoreListener {
        fun onRestore(id: Int)
    }

    fun setRestoreListener(listener: RestoreListener?) {
        mRestoreListener = listener
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        val mTitle: TextView = itemView.findViewById(R.id.title)
        val mSubTitle: TextView = itemView.findViewById(R.id.subtitle)
        val mAlarm: TextView = itemView.findViewById(R.id.alarm)
        val mDate: TextView = itemView.findViewById(R.id.date)
        val mRestore: TextView = itemView.findViewById(R.id.restore)
        val mPinned: TextView = itemView.findViewById(R.id.pinned)
        val mLayout: RelativeLayout = itemView.findViewById(R.id.layout)
        val mIcon: ImageView = itemView.findViewById(R.id.icon)

        @JvmField
        var mId: Int? = null

        @JvmField
        var mDismissed: Boolean? = null
    }

    init {
        val themes: Resources.Theme = mContext.theme
        val storedValueInTheme = TypedValue()
        if (themes.resolveAttribute(R.attr.selected, storedValueInTheme, true)) {
            mSelectedColor = storedValueInTheme.data
        } else {
            mSelectedColor = Color.LTGRAY
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, cursor: Cursor) {
        val vh = holder as ViewHolder
        val position = cursor.position
        val id = cursor.getInt(0)
        val dismissed = cursor.getInt(6) == 1
        val pinned = cursor.getInt(7) == 1
        val alarm = cursor.getLong(5)

        val title = if (cursor.isNull(1)) "" else cursor.getString(1)
        val longText = if (cursor.isNull(2)) "" else cursor.getString(2)
        vh.mTitle.text = title
        vh.mSubTitle.text = longText
        vh.mDate.text = naturalTime(Date(cursor.getLong(3))).toString()
        vh.mId = id
        vh.mDismissed = dismissed
        vh.mPinned.visibility = if (pinned) View.VISIBLE else View.GONE
        val icon = if (cursor.isNull(4)) null else cursor.getString(4)

        val iconRes = when (icon) {
            NotificationItem.CHECKMARK_GREEN -> R.drawable.ic_checkmark_green
            NotificationItem.CHECKMARK_ORANGE -> R.drawable.ic_checkmark_orange
            NotificationItem.CHECKMARK_RED -> R.drawable.ic_checkmark_red
            else -> R.drawable.ic_checkmark_blue
        }
        vh.mIcon.setImageDrawable(mContext.resources.getDrawable(iconRes))

        if (alarm > 0) {
            vh.mAlarm.text = naturalTime(Date(alarm)).toString()
            vh.mAlarm.visibility = View.VISIBLE
        } else {
            vh.mAlarm.text = mContext.resources.getString(R.string.not_set)
            vh.mAlarm.visibility = View.INVISIBLE
        }

        if (dismissed) {
            vh.mLayout.setBackgroundColor(mSelectedColor)
            vh.mLayout.setOnClickListener(null)
            vh.mRestore.visibility = View.VISIBLE
            vh.mRestore.setOnClickListener {
                mRestoreListener?.onRestore(id)
            }
        } else {
            vh.mRestore.visibility = View.GONE
            vh.mRestore.setOnClickListener(null)
            vh.mLayout.setOnClickListener {
                val i = Intent(mContext, DetailActivity::class.java)
                val iBundle = Bundle()
                iBundle.putInt("id", id)
                i.putExtras(iBundle)
                mContext.startActivity(i)
            }
            vh.mLayout.setBackgroundColor(Color.TRANSPARENT)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.row_notification_item, parent, false)
        return ViewHolder(view)
    }

    fun refreshCursor(c: Cursor) {
        changeCursor(c)
    }
}
