package com.littleblackbox.app

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import com.littleblackbox.app.data.Graph

class LittleBlackBoxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        // 支持 GIF / 动态 WebP：Android 9+ 用系统 ImageDecoder，低版本回退到 Movie 解码器
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(AnimatedImageDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .build()
        }
    }
}
