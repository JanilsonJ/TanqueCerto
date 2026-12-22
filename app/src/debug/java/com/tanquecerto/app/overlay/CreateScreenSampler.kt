package com.tanquecerto.app.overlay

import android.content.Context
import com.tanquecerto.app.sampling.FileScreenSampler

internal fun createScreenSampler(context: Context): ScreenSampler = FileScreenSampler.from(context)
