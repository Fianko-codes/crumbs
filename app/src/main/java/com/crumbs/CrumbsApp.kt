package com.crumbs

import android.app.Application
import com.crumbs.payments.CrumbLedger
import com.crumbs.widget.CrumbsWidget
import java.io.File

class CrumbsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // The listener service can start this process without the screen, so the ledger is read here.
        CrumbLedger.attach(File(filesDir, "ledger.json"))
        CrumbLedger.onChange = { CrumbsWidget.refresh(this) }
    }
}
