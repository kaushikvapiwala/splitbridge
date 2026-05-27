package com.splitbridge.core

import android.util.Log

object AppLog {
  fun d(tag: String, message: String) {
    Log.d(tag, message)
  }

  fun i(tag: String, message: String) {
    Log.i(tag, message)
  }

  fun w(tag: String, message: String) {
    Log.w(tag, message)
  }

  fun e(tag: String, message: String, throwable: Throwable? = null) {
    Log.e(tag, message, throwable)
  }
}
