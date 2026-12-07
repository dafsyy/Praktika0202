
package com.example.libra

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

object BottomNavigation {

    enum class Tab {
        CATALOG,
        BOOKINGS,
        MY_BOOKS
    }

    fun setup(activity: Activity, selectedTab: Tab) {

        val catalog = activity.findViewById<LinearLayout>(
            R.id.navCatalog
        )

        val bookings = activity.findViewById<LinearLayout>(
            R.id.navBookings
        )

        val myBooks = activity.findViewById<LinearLayout>(
            R.id.navProfile
        )

        updateTab(catalog, selectedTab == Tab.CATALOG)
        updateTab(bookings, selectedTab == Tab.BOOKINGS)
        updateTab(myBooks, selectedTab == Tab.MY_BOOKS)

        catalog.setOnClickListener {
            navigate(activity, MainActivity::class.java)
        }

        bookings.setOnClickListener {
            navigate(activity, HistoryActivity::class.java)
        }

        myBooks.setOnClickListener {
            navigate(activity, MyBooksActivity::class.java)
        }
    }

    private fun updateTab(
        tab: LinearLayout,
        selected: Boolean
    ) {
        val icon = tab.getChildAt(0) as ImageView
        val title = tab.getChildAt(1) as TextView
        val indicator = tab.getChildAt(2) as View

        val activeColor = android.graphics.Color.parseColor("#194D35")
        val inactiveColor = android.graphics.Color.parseColor("#84908A")

        icon.setColorFilter(
            if (selected) activeColor else inactiveColor
        )

        title.setTextColor(
            if (selected) activeColor else inactiveColor
        )

        title.textSize = 13f
        title.setTypeface(
            null,
            if (selected) android.graphics.Typeface.BOLD
            else android.graphics.Typeface.NORMAL
        )

        indicator.visibility =
            if (selected) View.VISIBLE else View.INVISIBLE
    }

    private fun navigate(
        activity: Activity,
        destination: Class<out Activity>
    ) {
        if (activity::class.java == destination) return

        val intent = Intent(activity, destination).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        activity.startActivity(intent)
        activity.finish()
    }
}
