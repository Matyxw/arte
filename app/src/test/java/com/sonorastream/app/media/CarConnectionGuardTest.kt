package com.sonorastream.app.media

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageInfo
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.Settings
import androidx.car.app.connection.CarConnection
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CarConnectionGuardTest {

    @Test
    fun `resolveCarSafeSessionContext wraps ContentResolver and CarConnectionGuardProvider returns not connected`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertFalse(MusicPlaybackService.hasCarConnectionProvider(app))

        val safeContext = MusicPlaybackService.resolveCarSafeSessionContext(app)
        assertSame(safeContext, safeContext.applicationContext)
        assertNotSame(app.contentResolver, safeContext.contentResolver)

        val provider = MusicPlaybackService.CarConnectionGuardProvider(app.contentResolver).apply {
            attachInfo(
                app,
                ProviderInfo().apply {
                    authority = MusicPlaybackService.CAR_CONNECTION_AUTHORITY
                    packageName = app.packageName
                    exported = false
                }
            )
        }
        val uri = Uri.parse("content://${MusicPlaybackService.CAR_CONNECTION_AUTHORITY}")
        provider.query(uri, arrayOf("CarConnectionState"), null, null, null).use { cursor ->
            assertNotNull(cursor)
            assertTrue(cursor!!.moveToFirst())
            assertEquals(
                CarConnection.CONNECTION_TYPE_NOT_CONNECTED,
                cursor.getInt(cursor.getColumnIndexOrThrow("CarConnectionState"))
            )
        }
        provider.query(uri, arrayOf("CarConnectionState"), Bundle.EMPTY, CancellationSignal()).use { cursor ->
            assertNotNull(cursor)
            assertTrue(cursor!!.moveToFirst())
            assertEquals(
                CarConnection.CONNECTION_TYPE_NOT_CONNECTED,
                cursor.getInt(cursor.getColumnIndexOrThrow("CarConnectionState"))
            )
        }

        // Verify delegating Settings.Secure does not crash
        Settings.Secure.getString(
            safeContext.contentResolver,
            "enabled_notification_listeners"
        )
    }

    @Test
    fun `resolveCarSafeSessionContext returns baseContext untouched when provider is installed`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val gearheadPkg = "com.google.android.projection.gearhead"
        val providerInfo = ProviderInfo().apply {
            authority = MusicPlaybackService.CAR_CONNECTION_AUTHORITY
            packageName = gearheadPkg
            name = FakeCarProvider::class.java.name
            exported = true
        }
        val pkgInfo = PackageInfo().apply {
            packageName = gearheadPkg
            providers = arrayOf(providerInfo)
        }
        @Suppress("DEPRECATION")
        Shadows.shadowOf(app.packageManager).installPackage(pkgInfo)

        assertTrue(MusicPlaybackService.hasCarConnectionProvider(app))
        assertSame(app, MusicPlaybackService.resolveCarSafeSessionContext(app))
    }

    class FakeCarProvider : ContentProvider() {
        override fun onCreate(): Boolean = true
        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor = MatrixCursor(arrayOf("CarConnectionState")).apply {
            addRow(arrayOf(CarConnection.CONNECTION_TYPE_PROJECTION))
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int = 0
    }
}
