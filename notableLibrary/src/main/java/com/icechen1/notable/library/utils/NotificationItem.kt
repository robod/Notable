package com.icechen1.notable.library.utils

class NotificationItem {
    @JvmField
    var id: Int = 0
    private var title: String? = null
    private var icon: String? = null
    private var longtext: String? = null
    private var timestamp: Long = 0
    private var reminderTimestamp: Long = 0
    private var dismissed: Boolean = false
    private var pinned: Boolean = false

    companion object {
        const val CHECKMARK_GRAY = "checkmark_gray"
        const val CHECKMARK_ORANGE = "checkmark_orange"
        const val CHECKMARK_RED = "checkmark_red"
        const val CHECKMARK_GREEN = "checkmark_green"
    }

    // constructor
    constructor(id: Int, title: String?, longtext: String?, icon: String?) {
        this.id = id
        this.title = title
        this.longtext = longtext
        this.icon = icon
    }

    // constructor
    constructor(id: Int, title: String?, longtext: String?, icon: String?, reminder_timestamp: Long) {
        this.id = id
        this.title = title
        this.longtext = longtext
        this.icon = icon
        this.reminderTimestamp = reminder_timestamp
    }

    // constructor
    constructor(id: Int, title: String?, icon: String?) {
        this.id = id
        this.title = title
        this.icon = icon
    }

    constructor()

    fun getID(): Int {
        return id
    }

    fun setID(l: Int) {
        id = l
    }

    fun getTitle(): String? {
        return title
    }

    fun setTitle(title: String?) {
        this.title = title
    }

    fun getLongText(): String? {
        return longtext
    }

    fun setLongText(text: String?) {
        longtext = text
    }

    fun getIcon(): String? {
        return icon
    }

    fun setIcon(icon: String?) {
        this.icon = icon
    }

    fun getTime(): Long {
        return timestamp
    }

    fun setTime(time: Long) {
        timestamp = time
    }

    fun getReminderTime(): Long {
        return reminderTimestamp
    }

    fun setReminderTime(time: Long) {
        reminderTimestamp = time
    }

    fun getDismissed(): Boolean {
        return dismissed
    }

    fun setDismissed(b: Boolean) {
        dismissed = b
    }

    fun getPinned(): Boolean {
        return pinned
    }

    fun setPinned(b: Boolean) {
        pinned = b
    }
}
