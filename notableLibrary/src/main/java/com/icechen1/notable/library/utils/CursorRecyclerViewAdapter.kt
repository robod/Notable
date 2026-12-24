package com.icechen1.notable.library.utils
/*
 * Copyright (C) 2014 skyfish.jy@gmail.com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

import android.database.Cursor
import android.database.DataSetObserver
import androidx.recyclerview.widget.RecyclerView

/**
 * Created by skyfishjy on 10/31/14.
 */

abstract class CursorRecyclerViewAdapter<VH : RecyclerView.ViewHolder, C : Cursor>(
    cursor: C?
) : RecyclerView.Adapter<VH>() {

    private var mCursor: C? = cursor

    private var mDataValid: Boolean = cursor != null

    private var mRowIdColumn: Int = if (cursor != null) findRowIdColumn(cursor) else -1

    private val mDataSetObserver = NotifyingDataSetObserver()

    init {
        cursor?.registerDataSetObserver(mDataSetObserver)
    }

    override fun getItemCount(): Int {
        val cursor = mCursor
        return if (mDataValid && cursor != null) cursor.count else 0
    }

    override fun getItemId(position: Int): Long {
        val cursor = mCursor
        if (mDataValid && cursor != null && mRowIdColumn != -1 && cursor.moveToPosition(position)) {
            return cursor.getLong(mRowIdColumn)
        }
        return 0
    }

    override fun setHasStableIds(hasStableIds: Boolean) {
        super.setHasStableIds(true)
    }

    abstract fun onBindViewHolder(viewHolder: VH, cursor: C)

    override fun onBindViewHolder(viewHolder: VH, position: Int) {
        if (!mDataValid) {
            throw IllegalStateException("this should only be called when the cursor is valid")
        }
        val cursor = mCursor!!
        if (!cursor.moveToPosition(position)) {
            throw IllegalStateException("couldn't move cursor to position $position")
        }
        onBindViewHolder(viewHolder, cursor)
    }

    /**
     * Change the underlying cursor to a new cursor. If there is an existing cursor it will be
     * closed.
     */
    fun changeCursor(cursor: C?) {
        val old = swapCursor(cursor)
        old?.close()
    }

    /**
     * Swap in a new Cursor, returning the old Cursor. Unlike
     * [.changeCursor], the returned old Cursor is *not* closed.
     */
    fun swapCursor(newCursor: C?): Cursor? {
        if (newCursor == mCursor) {
            return null
        }
        val oldCursor = mCursor
        oldCursor?.unregisterDataSetObserver(mDataSetObserver)
        mCursor = newCursor
        if (newCursor != null) {
            newCursor.registerDataSetObserver(mDataSetObserver)
            mRowIdColumn = findRowIdColumn(newCursor)
            mDataValid = true
        } else {
            mRowIdColumn = -1
            mDataValid = false
        }
        notifyDataSetChanged()
        return oldCursor
    }

    private inner class NotifyingDataSetObserver : DataSetObserver() {
        override fun onChanged() {
            super.onChanged()
            mDataValid = true
            notifyDataSetChanged()
        }

        override fun onInvalidated() {
            super.onInvalidated()
            mDataValid = false
            notifyDataSetChanged()
        }
    }

    private fun findRowIdColumn(cursor: Cursor): Int {
        var index = cursor.getColumnIndex("_id")
        if (index == -1) {
            index = cursor.getColumnIndex("id")
        }
        return index
    }
}
