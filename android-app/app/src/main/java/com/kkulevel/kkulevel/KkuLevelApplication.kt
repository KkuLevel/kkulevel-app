package com.kkulevel.kkulevel

import android.app.Application
import com.kkulevel.kkulevel.feature.auth.social.initKakao
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class KkuLevelApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // 키가 없는 빌드는 초기화하지 않아요. 카카오 버튼을 누르면 "준비 중" 안내가 나와요
        initKakao(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
    }
}
