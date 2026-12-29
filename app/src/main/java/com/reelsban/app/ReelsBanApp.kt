package com.reelsban.app

import android.app.Application
import com.reelsban.app.data.BlockStatsRepository

class ReelsBanApp : Application() {
    val repository: BlockStatsRepository by lazy {
        BlockStatsRepository(this)
    }
}
