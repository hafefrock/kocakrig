package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ProjectData
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Portable `.kocak` ZIP backup & restore utility.
 * Bundles `project.json` plus any referenced local media (backgrounds, voiceover, BGM, custom SFX, image stickers, image props).
 */
object ProjectBackupManager {
    private const val PROJECT_ENTRY = "project.json"
    private const val ASSET_PREFIX = "assets/"

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }
    private val projectAdapter by lazy { moshi.adapter(ProjectData::class.java) }

    suspend fun exportProjectZip(
        context: Context,
        project: ProjectData,
        outputUri: Uri,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pathToZipEntry = mutableMapOf<String, String>()
            val filesToPack = mutableListOf<Pair<File, String>>()

            fun registerAsset(path: String?): String? {
                if (path.isNullOrBlank()) return path
                val file = File(path)
                if (!file.exists() || !file.isFile) return path
                pathToZipEntry[path]?.let { return it }
                val ext = file.extension.lowercase().takeIf { it.isNotBlank() && it.length <= 6 } ?: "bin"
                val entryName = "${ASSET_PREFIX}asset_${pathToZipEntry.size}.$ext"
                pathToZipEntry[path] = entryName
                filesToPack.add(file to entryName)
                return entryName
            }

            // Rewrite local absolute paths to portable zip-relative entries inside the serialized copy
            val portableProject = project.copy(
                bgmPath = registerAsset(project.bgmPath),
                scenes = project.scenes.map { sc ->
                    sc.copy(
                        customBgUri = registerAsset(sc.customBgUri),
                        audioPath = registerAsset(sc.audioPath),
                        voiceClips = sc.voiceClips.map { vc ->
                            vc.copy(path = registerAsset(vc.path) ?: vc.path)
                        },
                        sfxEvents = sc.sfxEvents.map { ev ->
                            ev.copy(customPath = registerAsset(ev.customPath))
                        },
                        stickers = sc.stickers.map { stk ->
                            stk.copy(customImagePath = registerAsset(stk.customImagePath))
                        },
                        props = sc.props.map { pr ->
                            pr.copy(customImagePath = registerAsset(pr.customImagePath))
                        },
                    )
                },
            )

            val outStream = context.contentResolver.openOutputStream(outputUri)
                ?: error("Tidak bisa menulis ke lokasi tujuan.")
            outStream.use { rawOut ->
                ZipOutputStream(rawOut.buffered()).use { zos ->
                    // 1. project.json
                    zos.putNextEntry(ZipEntry(PROJECT_ENTRY))
                    zos.write(projectAdapter.toJson(portableProject).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    // 2. Embedded media assets
                    val buf = ByteArray(16 * 1024)
                    for ((file, entryName) in filesToPack) {
                        zos.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { fis ->
                            while (true) {
                                val read = fis.read(buf)
                                if (read <= 0) break
                                zos.write(buf, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }
            }
        }
    }

    suspend fun importProjectZip(
        context: Context,
        inputUri: Uri,
    ): Result<ProjectData> = withContext(Dispatchers.IO) {
        runCatching {
            val newProjId = UUID.randomUUID().toString()
            val targetRoot = File(context.filesDir, "imported_projects/$newProjId").apply { mkdirs() }
            val canonicalRoot = targetRoot.canonicalFile
            val assetEntryToFile = mutableMapOf<String, String>()
            var projectJson: String? = null

            val inStream = context.contentResolver.openInputStream(inputUri)
                ?: error("Tidak bisa membuka file backup.")
            inStream.use { rawIn ->
                ZipInputStream(rawIn.buffered()).use { zis ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val name = entry.name
                        if (!entry.isDirectory) {
                            when {
                                name == PROJECT_ENTRY -> {
                                    projectJson = zis.readBytes().toString(Charsets.UTF_8)
                                }
                                name.startsWith(ASSET_PREFIX) -> {
                                    val safeName = File(name).name
                                    val dest = File(targetRoot, safeName).canonicalFile
                                    // Zip-slip protection
                                    if (dest.path.startsWith(canonicalRoot.path + File.separator)) {
                                        FileOutputStream(dest).use { fos ->
                                            while (true) {
                                                val read = zis.read(buf)
                                                if (read <= 0) break
                                                fos.write(buf, 0, read)
                                            }
                                        }
                                        assetEntryToFile[name] = dest.absolutePath
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }

            val json = projectJson ?: error("File backup tidak valid (project.json tidak ditemukan).")
            val decoded = projectAdapter.fromJson(json) ?: error("Gagal membaca data proyek.")

            fun resolveAsset(pathOrEntry: String?): String? {
                if (pathOrEntry.isNullOrBlank()) return null
                assetEntryToFile[pathOrEntry]?.let { return it }
                return pathOrEntry.takeIf { File(it).exists() }
            }

            decoded.copy(
                id = newProjId,
                updatedAt = System.currentTimeMillis(),
                bgmPath = resolveAsset(decoded.bgmPath),
                scenes = decoded.scenes.map { sc ->
                    sc.copy(
                        customBgUri = resolveAsset(sc.customBgUri),
                        audioPath = resolveAsset(sc.audioPath),
                        voiceClips = sc.voiceClips.mapNotNull { vc ->
                            resolveAsset(vc.path)?.let { vc.copy(path = it) }
                        },
                        sfxEvents = sc.sfxEvents.map { ev ->
                            ev.copy(customPath = resolveAsset(ev.customPath))
                        },
                        stickers = sc.stickers.map { stk ->
                            stk.copy(customImagePath = resolveAsset(stk.customImagePath))
                        },
                        props = sc.props.map { pr ->
                            pr.copy(customImagePath = resolveAsset(pr.customImagePath))
                        },
                    )
                },
            )
        }
    }
}
