package com.cosmic.dailydiary.data

import android.content.Context
import android.content.SharedPreferences
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File

/**
 * In-memory [SharedPreferences] implementation for pure JVM unit tests.
 * Used because Robolectric's `nativeruntime-dist-compat:1.0.16` artifact hit
 * Maven Central HTTP 429 per-IP download limits in this environment.
 */
class FakeSharedPreferences : SharedPreferences {
    val store: MutableMap<String, Any?> = LinkedHashMap()
    private val listeners = LinkedHashSet<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): MutableMap<String, *> = HashMap(store)

    override fun getString(key: String?, defValue: String?): String? =
        (store[key] as? String) ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (store[key] as? Set<String>)?.toMutableSet() ?: defValues

    override fun getInt(key: String?, defValue: Int): Int =
        (store[key] as? Int) ?: defValue

    override fun getLong(key: String?, defValue: Long): Long =
        (store[key] as? Long) ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float =
        (store[key] as? Float) ?: defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        (store[key] as? Boolean) ?: defValue

    override fun contains(key: String?): Boolean = store.containsKey(key)

    override fun edit(): SharedPreferences.Editor = FakeEditor()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
        if (listener != null) listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
        if (listener != null) listeners.remove(listener)
    }

    private inner class FakeEditor : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private var clearRequested = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = values?.toSet()
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun remove(key: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = REMOVED
        }

        override fun clear(): SharedPreferences.Editor = apply {
            clearRequested = true
        }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            val changed = LinkedHashSet<String>()
            if (clearRequested) {
                changed.addAll(store.keys)
                store.clear()
            }
            pending.forEach { (key, value) ->
                if (value === REMOVED || value == null) {
                    if (store.remove(key) != null) changed.add(key)
                } else {
                    store[key] = value
                    changed.add(key)
                }
            }
            changed.forEach { key ->
                listeners.forEach { it.onSharedPreferenceChanged(this@FakeSharedPreferences, key) }
            }
        }
    }

    private companion object {
        val REMOVED = Any()
    }
}

fun mockAppContext(
    prefs: FakeSharedPreferences = FakeSharedPreferences(),
    filesDir: File = File(System.getProperty("java.io.tmpdir"), "dailydiary-test-files"),
    externalDir: File? = null,
    cacheDir: File = File(System.getProperty("java.io.tmpdir"), "dailydiary-test-cache")
): Context {
    val context = mock(Context::class.java)
    `when`(context.applicationContext).thenReturn(context)
    `when`(context.packageName).thenReturn("com.cosmic.dailydiary")
    `when`(context.getSharedPreferences(anyString(), anyInt())).thenReturn(prefs)
    `when`(context.filesDir).thenReturn(filesDir)
    `when`(context.cacheDir).thenReturn(cacheDir)
    `when`(context.getExternalFilesDir(anyString())).thenAnswer { invocation ->
        val sub = invocation.getArgument<String?>(0)
        if (externalDir == null) null else if (sub.isNullOrEmpty()) externalDir else File(externalDir, sub)
    }
    return context
}
