package com.icechen1.notable.library;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.annotation.SuppressLint;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.ItemTouchHelper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;

import com.icechen1.notable.library.utils.DynamicColorsHelper;
import com.icechen1.notable.library.utils.NotificationAdapter;
import com.icechen1.notable.library.utils.NotificationDataSource;
import com.icechen1.notable.library.utils.NotificationItem;
import com.icechen1.notable.library.utils.UndoSnackbar;

import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends AppCompatActivity {

    private RecyclerView mRecyclerView;
    private NotificationAdapter mAdapter;
    private NotificationDataSource mDb;
    private View mEmptyView;
    private MenuItem mClearHistoryItem;
    private EditText mSearchBox;
    private String mFilter = "";
    private boolean mGroupByColor;
    private MenuItem mGroupItem;

    private BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshHistory();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        boolean darkTheme = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("dark_theme", false);
        if (darkTheme){
            setTheme(R.style.AppThemeDark);
        }
        DynamicColorsHelper.apply(this, darkTheme);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        int mScrollPosition = 0;
        if (savedInstanceState != null) {
            //restore state
            mScrollPosition = savedInstanceState.getInt("currentIndex", 0);
            mGroupByColor = savedInstanceState.getBoolean("groupByColor", false);
        }

        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.inflateMenu(R.menu.menu_history);
        mClearHistoryItem = toolbar.getMenu().findItem(R.id.menu_clear_history);
        mGroupItem = toolbar.getMenu().findItem(R.id.menu_group_color);
        if (mGroupItem != null) {
            mGroupItem.setChecked(mGroupByColor);
        }
        toolbar.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                if (item.getItemId() == R.id.menu_clear_history) {
                    confirmClearHistory();
                    return true;
                }
                if (item.getItemId() == R.id.menu_group_color) {
                    mGroupByColor = !mGroupByColor;
                    item.setChecked(mGroupByColor);
                    refreshHistory();
                    return true;
                }
                return false;
            }
        });

        mRecyclerView = (RecyclerView) findViewById(R.id.recyclerView);
        mRecyclerView.setHasFixedSize(true);

        RecyclerView.LayoutManager mLayoutManager = setRecyclerViewLayoutManager(mRecyclerView);

        mEmptyView = findViewById(R.id.emptyView);

        mSearchBox = (EditText) findViewById(R.id.searchBox);
        if (mSearchBox != null) {
            mSearchBox.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    mFilter = s == null ? "" : s.toString().trim();
                    refreshHistory();
                }
            });
        }

        mDb = new NotificationDataSource(this);
        mDb.open();
        Cursor c = mDb.query(mFilter, mGroupByColor);
        mAdapter = new NotificationAdapter(this, c);
        mAdapter.setRestoreListener(new NotificationAdapter.RestoreListener() {
            @Override
            public void onRestore(int id) {
                if (mDb == null) {
                    return;
                }
                NotificationItem item = mDb.getItem(id);
                if (item == null) {
                    return;
                }
                item.setDismissed(false);
                NotificationService.restoreItemAsync(HistoryActivity.this, item);
            }
        });
        mRecyclerView.setAdapter(mAdapter);
        updateEmptyView(c);
        updateClearHistoryMenu();

        //scroll to saved position
        int count = mLayoutManager.getChildCount();
        if (mScrollPosition != RecyclerView.NO_POSITION && mScrollPosition < count) {
            mLayoutManager.scrollToPosition(mScrollPosition);
        }

        setUpSwipeToDismiss();
        applyEdgeToEdgeInsets();

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void applyEdgeToEdgeInsets() {
        if (Build.VERSION.SDK_INT < 35) {
            return;
        }
        final View root = findViewById(R.id.historyRoot);
        final View appBar = findViewById(R.id.appBar);
        if (root == null) {
            return;
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, new OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View v, WindowInsetsCompat insets) {
                v.setPadding(
                        insets.getSystemWindowInsetLeft(),
                        0,
                        insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom());
                if (appBar != null) {
                    appBar.setPadding(appBar.getPaddingLeft(),
                            insets.getSystemWindowInsetTop(),
                            appBar.getPaddingRight(),
                            appBar.getPaddingBottom());
                }
                return insets;
            }
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void refreshHistory() {
        if (mDb == null || mAdapter == null) {
            return;
        }
        Cursor c = mDb.query(mFilter, mGroupByColor);
        mAdapter.refreshCursor(c);
        updateEmptyView(c);
        updateClearHistoryMenu();
    }

    private void updateEmptyView(Cursor c) {
        if (mEmptyView == null) {
            return;
        }
        int count = c == null ? 0 : c.getCount();
        if (mEmptyView instanceof android.widget.TextView) {
            ((android.widget.TextView) mEmptyView).setText(
                    mFilter.length() == 0 ? R.string.no_history : R.string.no_results);
        }
        mEmptyView.setVisibility(count > 0 ? View.GONE : View.VISIBLE);
    }

    private void updateClearHistoryMenu() {
        if (mClearHistoryItem == null || mDb == null) {
            return;
        }
        mClearHistoryItem.setVisible(mDb.countDismissed() > 0);
    }

    private void confirmClearHistory() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.clear_history_confirm)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (mDb == null) {
                            return;
                        }
                        final List<NotificationItem> removed = new ArrayList<NotificationItem>();
                        for (NotificationItem item : mDb.getAllItems()) {
                            if (item != null && item.getDismissed()) {
                                removed.add(item);
                            }
                        }
                        mDb.deleteDismissed();
                        refreshHistory();
                        if (!removed.isEmpty()) {
                            View root = findViewById(R.id.historyRoot);
                            UndoSnackbar.show(root, new Runnable() {
                                @Override
                                public void run() {
                                    if (mDb == null) {
                                        return;
                                    }
                                    for (NotificationItem item : removed) {
                                        mDb.restoreItem(item);
                                    }
                                    refreshHistory();
                                }
                            }, null);
                        }
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    public void onResume(){
        super.onResume();
        IntentFilter filter = new IntentFilter();
        filter.addAction("com.icechen1.notable.DATABASE_CHANGED");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    public void onStop(){
        super.onStop();
        unregisterReceiver(receiver);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("groupByColor", mGroupByColor);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mDb != null) {
            mDb.close();
        }
    }

    public void setUpSwipeToDismiss(){
        ItemTouchHelper.SimpleCallback simpleItemTouchCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public int getSwipeDirs(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
                if (viewHolder instanceof NotificationAdapter.ViewHolder &&
                        !((NotificationAdapter.ViewHolder) viewHolder).mDismissed){
                    return 0;
                }
                return super.getSwipeDirs(recyclerView, viewHolder);
            }

            @Override
            public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder, RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int swipeDir) {
                if (!(viewHolder instanceof NotificationAdapter.ViewHolder)) {
                    return;
                }
                final Integer idValue = ((NotificationAdapter.ViewHolder) viewHolder).mId;
                if (idValue == null || mDb == null) {
                    return;
                }
                final NotificationItem removed = mDb.getItem(idValue);
                if (removed == null) {
                    refreshHistory();
                    return;
                }
                mDb.deleteItem(idValue);
                refreshHistory();
                View root = findViewById(R.id.historyRoot);
                UndoSnackbar.show(root, new Runnable() {
                    @Override
                    public void run() {
                        if (mDb == null) {
                            return;
                        }
                        mDb.restoreItem(removed);
                        refreshHistory();
                    }
                }, null);
            }
        };

        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(simpleItemTouchCallback);
        itemTouchHelper.attachToRecyclerView(mRecyclerView);
    }

    /**
     * Set RecyclerView's LayoutManager
     */
    public LinearLayoutManager setRecyclerViewLayoutManager(RecyclerView recyclerView){
        int scrollPosition = 0;

        // If a layout manager has already been set, get current scroll position.
        if (recyclerView.getLayoutManager() != null) {
            scrollPosition = ((LinearLayoutManager)recyclerView.getLayoutManager()).findFirstCompletelyVisibleItemPosition();
        }

        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);

        recyclerView.setLayoutManager(linearLayoutManager);
        recyclerView.scrollToPosition(scrollPosition);
        return linearLayoutManager;
    }
}
