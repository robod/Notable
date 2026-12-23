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
import android.support.design.widget.Snackbar;
import android.annotation.SuppressLint;
import android.support.v4.view.OnApplyWindowInsetsListener;
import android.support.v4.view.ViewCompat;
import android.support.v4.view.WindowInsetsCompat;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.support.v7.widget.Toolbar;
import android.support.v7.widget.helper.ItemTouchHelper;
import android.view.MenuItem;
import android.view.View;

import com.icechen1.notable.library.utils.NotificationAdapter;
import com.icechen1.notable.library.utils.NotificationDataSource;

public class HistoryActivity extends AppCompatActivity {

    private RecyclerView mRecyclerView;
    private NotificationAdapter mAdapter;
    private NotificationDataSource mDb;
    private View mEmptyView;
    private MenuItem mClearHistoryItem;

    private BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshHistory();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean("dark_theme", false)){
            setTheme(R.style.AppThemeDark);
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        int mScrollPosition = 0;
        if (savedInstanceState != null) {
            //restore state
            mScrollPosition = savedInstanceState.getInt("currentIndex", 0);
        }

        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.inflateMenu(R.menu.menu_history);
        mClearHistoryItem = toolbar.getMenu().findItem(R.id.menu_clear_history);
        toolbar.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                if (item.getItemId() == R.id.menu_clear_history) {
                    confirmClearHistory();
                    return true;
                }
                return false;
            }
        });

        mRecyclerView = (RecyclerView) findViewById(R.id.recyclerView);
        mRecyclerView.setHasFixedSize(true);

        RecyclerView.LayoutManager mLayoutManager = setRecyclerViewLayoutManager(mRecyclerView);

        mEmptyView = findViewById(R.id.emptyView);

        mDb = new NotificationDataSource(this);
        mDb.open();
        Cursor c = mDb.query();
        mAdapter = new NotificationAdapter(this, c);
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
        Cursor c = mDb.query();
        mAdapter.refreshCursor(c);
        updateEmptyView(c);
        updateClearHistoryMenu();
    }

    private void updateEmptyView(Cursor c) {
        if (mEmptyView == null) {
            return;
        }
        int count = c == null ? 0 : c.getCount();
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
                        mDb.deleteDismissed();
                        refreshHistory();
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
                // Remove item
                final boolean[] undone = {false};
                if (viewHolder instanceof NotificationAdapter.ViewHolder){
                    final Integer idValue = ((NotificationAdapter.ViewHolder) viewHolder).mId;
                    if (idValue == null) {
                        return;
                    }
                    final int id = idValue;
                    Snackbar.make(viewHolder.itemView, getResources().getString(R.string.deleted_item), Snackbar.LENGTH_LONG)
                        .setAction(getResources().getString(R.string.undo), new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                // undo
                                undone[0] = true;
                                mAdapter.notifyDataSetChanged();
                            }
                        })
                        .setCallback(new Snackbar.Callback() {
                            @Override
                            public void onDismissed(Snackbar snackbar, int event) {
                                if (!undone[0] && !isFinishing()
                                        && (Build.VERSION.SDK_INT < 17 || !isDestroyed())) {
                                    mDb.deleteItem(id);
                                    refreshHistory();
                                }
                                super.onDismissed(snackbar, event);
                            }
                        })
                        .show();
                }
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
