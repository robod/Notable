package com.icechen1.notable.library.utils

class NotificationItem {
    var id: Int = 0
    var title: String? = null
    var icon: String? = null
    var longText: String? = null
    var time: Long = 0
    var reminderTime: Long = 0
    var dismissed: Boolean = false
    var pinned: Boolean = false

    companion object {
        const val CHECKMARK_GRAY = "checkmark_gray"
        const val CHECKMARK_ORANGE = "checkmark_orange"
        const val CHECKMARK_RED = "checkmark_red"
        const val CHECKMARK_GREEN = "checkmark_green"
    }
}
