package com.cosmic.dailydiary

import android.app.Application
import com.cosmic.dailydiary.data.DiaryDatabase

class DailyDiaryApp : Application() {
    val database: DiaryDatabase by lazy { DiaryDatabase.getInstance(this) }
}
