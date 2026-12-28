@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package dev.juanrincon.opensimmer.share

import dev.juanrincon.opensimmer.di.toByteArray
import dev.juanrincon.opensimmer.di.toNSData
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessGroup
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/** What the app and its share extension have in common. Also in both targets' entitlements. */
internal object AppGroup {
    const val ID = "group.dev.juanrincon.opensimmer"

    /** Null when the app was signed without the group. */
    val directory: String? by lazy {
        NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier(ID)?.path
    }

    val imports: SharedImportFiles? by lazy { directory?.let { SharedImportFiles("$it/imports") } }
}

/** The [SharedAccount] in the keychain, since it holds the session's token. */
internal object SharedAccountStore {
    private const val SERVICE = "dev.juanrincon.opensimmer.share"
    private const val ACCOUNT = "session"
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The keychain outlives the app being deleted, but the group's folder doesn't: without this
     * file, what is in the keychain belongs to an earlier install.
     */
    private val marker: String? get() = AppGroup.directory?.let { "$it/installed" }

    fun read(): SharedAccount? {
        if (marker?.let(NSFileManager.defaultManager::fileExistsAtPath) != true) return null
        val data = memScoped {
            val result = alloc<CFTypeRefVar>()
            val status = query({
                put(kSecReturnData, kCFBooleanTrue)
                put(kSecMatchLimit, kSecMatchLimitOne)
            }) { SecItemCopyMatching(it, result.ptr) }
            if (status == errSecSuccess) CFBridgingRelease(result.value) as? NSData else null
        } ?: return null
        return runCatching { json.decodeFromString<SharedAccount>(data.toByteArray().decodeToString()) }.getOrNull()
    }

    /** Returns whether it was stored. */
    fun write(account: SharedAccount): Boolean {
        val path = marker ?: return false
        val data = json.encodeToString(account).encodeToByteArray().toNSData()
        val values: CFMutableDictionaryRef.() -> Unit = {
            putRetained(kSecValueData, data)
            put(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
        }
        var status = query({}) { query -> dictionary(values) { SecItemUpdate(query, it) } }
        if (status == errSecItemNotFound) status = query(values) { SecItemAdd(it, null) }
        return status == errSecSuccess &&
            NSFileManager.defaultManager.createFileAtPath(path, contents = null, attributes = null)
    }

    private fun <T> query(more: CFMutableDictionaryRef.() -> Unit, use: (CFMutableDictionaryRef?) -> T): T =
        dictionary({
            put(kSecClass, kSecClassGenericPassword)
            putRetained(kSecAttrService, SERVICE)
            putRetained(kSecAttrAccount, ACCOUNT)
            // An app group also counts as a keychain group.
            putRetained(kSecAttrAccessGroup, AppGroup.ID)
            more()
        }, use)

    private fun <T> dictionary(fill: CFMutableDictionaryRef.() -> Unit, use: (CFMutableDictionaryRef?) -> T): T {
        val dictionary = CFDictionaryCreateMutable(
            null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr,
        )
        try {
            dictionary?.fill()
            return use(dictionary)
        } finally {
            CFRelease(dictionary)
        }
    }

    private fun CFMutableDictionaryRef.put(key: CFStringRef?, value: CFTypeRef?) =
        CFDictionarySetValue(this, key, value)

    /** The dictionary keeps its own reference, so the one made for it is given back. */
    private fun CFMutableDictionaryRef.putRetained(key: CFStringRef?, value: Any) {
        val reference = CFBridgingRetain(value)
        CFDictionarySetValue(this, key, reference)
        CFRelease(reference)
    }
}
