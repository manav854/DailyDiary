package com.cosmic.dailydiary

import android.app.Application
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.PreferencesManager

class DailyDiaryApp : Application() {
    val database: DiaryDatabase by lazy { DiaryDatabase.getInstance(this) }
    val preferences: PreferencesManager by lazy { PreferencesManager(this) }
}
