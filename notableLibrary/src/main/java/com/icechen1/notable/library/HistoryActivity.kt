package com.icechen1.notable.library

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import android.text.Editable
import android.text.TextWatcher
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.NotificationAdapter
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import com.icechen1.notable.library.utils.UndoSnackbar
import java.util.ArrayList

class HistoryActivity : AppCompatActivity() {

    private lateinit var mRecyclerView: RecyclerView
    private var mAdapter: NotificationAdapter? = null
    private var mDb: NotificationDataSource? = null
    private var mEmptyView: View? = null
    private var mClearHistoryItem: MenuItem? = null
    private var mSearchBox: EditText? = null
    private var mFilter = ""
    private var mGroupByColor = false
    private var mGroupItem: MenuItem? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshHistory()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val darkTheme = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.AppThemeDark)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        var mScrollPosition = 0
        if (savedInstanceState != null) {
            // restore state
            mScrollPosition = savedInstanceState.getInt("currentIndex", 0)
            mGroupByColor = savedInstanceState.getBoolean("groupByColor", false)
        }

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.inflateMenu(R.menu.menu_history)
        mClearHistoryItem = toolbar.menu.findItem(R.id.menu_clear_history)
        mGroupItem = toolbar.menu.findItem(R.id.menu_group_color)
        mGroupItem?.isChecked = mGroupByColor
        toolbar.setOnMenuItemClickListener(object : Toolbar.OnMenuItemClickListener {
            override fun onMenuItemClick(item: MenuItem): Boolean {
                if (item.itemId == R.id.menu_clear_history) {
                    confirmClearHistory()
                    return true
                }
                if (item.itemId == R.id.menu_group_color) {
                    mGroupByColor = !mGroupByColor
                    item.isChecked = mGroupByColor
                    refreshHistory()
                    return true
                }
                return false
            }
        })

        mRecyclerView = findViewById(R.id.recyclerView)
        mRecyclerView.setHasFixedSize(true)

        val mLayoutManager = setRecyclerViewLayoutManager(mRecyclerView)

        mEmptyView = findViewById(R.id.emptyView)

        mSearchBox = findViewById(R.id.searchBox)
        mSearchBox?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                mFilter = s?.toString()?.trim() ?: ""
                refreshHistory()
            }
        })

        mDb = NotificationDataSource(this)
        mDb!!.open()
        val c = mDb!!.query(mFilter, mGroupByColor)
        mAdapter = NotificationAdapter(this, c)
        mAdapter!!.setRestoreListener(object : NotificationAdapter.RestoreListener {
            override fun onRestore(id: Int) {
                val db = mDb ?: return
                val item: NotificationItem = db.getItem(id.toLong()) ?: return
                item.setDismissed(false)
                NotificationService.restoreItemAsync(this@HistoryActivity, item)
            }
        })
        mRecyclerView.adapter = mAdapter
        updateEmptyView(c)
        updateClearHistoryMenu()

        // scroll to saved position
        val count = mLayoutManager.childCount
        if (mScrollPosition != RecyclerView.NO_POSITION && mScrollPosition < count) {
            mLayoutManager.scrollToPosition(mScrollPosition)
        }

        setUpSwipeToDismiss()
        applyEdgeToEdgeInsets()

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    private fun applyEdgeToEdgeInsets() {
        if (Build.VERSION.SDK_INT < 35) {
            return
        }
        val root = findViewById<View>(R.id.historyRoot) ?: return
        val appBar = findViewById<View>(R.id.appBar)
        ViewCompat.setOnApplyWindowInsetsListener(root, object : OnApplyWindowInsetsListener {
            override fun onApplyWindowInsets(v: View, insets: WindowInsetsCompat): WindowInsetsCompat {
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    0,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
                if (appBar != null) {
                    appBar.setPadding(
                        appBar.paddingLeft,
                        insets.systemWindowInsetTop,
                        appBar.paddingRight,
                        appBar.paddingBottom
                    )
                }
                return insets
            }
        })
        ViewCompat.requestApplyInsets(root)
    }

    private fun refreshHistory() {
        if (mDb == null || mAdapter == null) {
            return
        }
        val c = mDb!!.query(mFilter, mGroupByColor)
        mAdapter!!.refreshCursor(c)
        updateEmptyView(c)
        updateClearHistoryMenu()
    }

    private fun updateEmptyView(c: Cursor?) {
        val empty = mEmptyView ?: return
        val count = c?.count ?: 0
        if (empty is TextView) {
            empty.setText(if (mFilter.isEmpty()) R.string.no_history else R.string.no_results)
        }
        empty.visibility = if (count > 0) View.GONE else View.VISIBLE
    }

    private fun updateClearHistoryMenu() {
        val clearItem = mClearHistoryItem ?: return
        val db = mDb ?: return
        clearItem.isVisible = db.countDismissed() > 0
    }

    private fun confirmClearHistory() {
        AlertDialog.Builder(this)
            .setMessage(R.string.clear_history_confirm)
            .setPositiveButton(android.R.string.ok, DialogInterface.OnClickListener { _, _ ->
                val db = mDb ?: return@OnClickListener
                val removed = ArrayList<NotificationItem>()
                for (item in db.getAllItems()) {
                    if (item != null && item.getDismissed()) {
                        removed.add(item)
                    }
                }
                db.deleteDismissed()
                refreshHistory()
                if (removed.isNotEmpty()) {
                    val root = findViewById<View>(R.id.historyRoot)
                    UndoSnackbar.show(root, Runnable {
                        val restoreDb = mDb ?: return@Runnable
                        for (item in removed) {
                            restoreDb.restoreItem(item)
                        }
                        refreshHistory()
                    }, null)
                }
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onResume() {
        super.onResume()
        val filter = IntentFilter()
        filter.addAction("com.icechen1.notable.DATABASE_CHANGED")
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(receiver)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("groupByColor", mGroupByColor)
    }

    override fun onDestroy() {
        super.onDestroy()
        mDb?.close()
    }

    fun setUpSwipeToDismiss() {
        val simpleItemTouchCallback = object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun getSwipeDirs(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
                if (viewHolder is NotificationAdapter.ViewHolder && viewHolder.mDismissed != true) {
                    return 0
                }
                return super.getSwipeDirs(recyclerView, viewHolder)
            }

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, swipeDir: Int) {
                if (viewHolder !is NotificationAdapter.ViewHolder) {
                    return
                }
                val idValue = viewHolder.mId
                val db = mDb
                if (idValue == null || db == null) {
                    return
                }
                val removed = db.getItem(idValue.toLong())
                if (removed == null) {
                    refreshHistory()
                    return
                }
                db.deleteItem(idValue)
                refreshHistory()
                val root = findViewById<View>(R.id.historyRoot)
                UndoSnackbar.show(root, Runnable {
                    val restoreDb = mDb ?: return@Runnable
                    restoreDb.restoreItem(removed)
                    refreshHistory()
                }, null)
            }
        }

        val itemTouchHelper = ItemTouchHelper(simpleItemTouchCallback)
        itemTouchHelper.attachToRecyclerView(mRecyclerView)
    }

    /**
     * Set RecyclerView's LayoutManager
     */
    fun setRecyclerViewLayoutManager(recyclerView: RecyclerView): LinearLayoutManager {
        var scrollPosition = 0

        // If a layout manager has already been set, get current scroll position.
        val existing = recyclerView.layoutManager
        if (existing != null) {
            scrollPosition = (existing as LinearLayoutManager).findFirstCompletelyVisibleItemPosition()
        }

        val linearLayoutManager = LinearLayoutManager(this)

        recyclerView.layoutManager = linearLayoutManager
        recyclerView.scrollToPosition(scrollPosition)
        return linearLayoutManager
    }
}
