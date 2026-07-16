package com.rasya.appforrf.runtime

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/** Rebuilds the string-pool chunk in a compiled AndroidManifest.xml. */
object BinaryAndroidManifestEditor {
    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val UTF8_FLAG = 0x00000100

    fun replaceStrings(input: ByteArray, replacements: Map<String, String>): ByteArray {
        require(input.u16(0) == RES_XML_TYPE) { "Template manifest is not binary Android XML." }
        val xmlHeaderSize = input.u16(2)
        var chunkOffset = xmlHeaderSize
        while (chunkOffset + 8 <= input.size) {
            val chunkType = input.u16(chunkOffset)
            val chunkSize = input.u32(chunkOffset + 4)
            require(chunkSize >= 8 && chunkOffset + chunkSize <= input.size) {
                "Template manifest contains an invalid chunk."
            }
            if (chunkType == RES_STRING_POOL_TYPE) {
                return rebuildStringPool(input, chunkOffset, replacements)
            }
            chunkOffset += chunkSize
        }
        error("Template manifest string pool was not found.")
    }

    internal fun strings(input: ByteArray): List<String> {
        val xmlHeaderSize = input.u16(2)
        var chunkOffset = xmlHeaderSize
        while (chunkOffset + 8 <= input.size) {
            val chunkSize = input.u32(chunkOffset + 4)
            if (input.u16(chunkOffset) == RES_STRING_POOL_TYPE) {
                return decodeStrings(input, chunkOffset)
            }
            chunkOffset += chunkSize
        }
        return emptyList()
    }

    private fun rebuildStringPool(
        input: ByteArray,
        poolOffset: Int,
        replacements: Map<String, String>
    ): ByteArray {
        val headerSize = input.u16(poolOffset + 2)
        val oldChunkSize = input.u32(poolOffset + 4)
        val stringCount = input.u32(poolOffset + 8)
        val styleCount = input.u32(poolOffset + 12)
        val flags = input.u32(poolOffset + 16)
        val stringsStart = input.u32(poolOffset + 20)
        val stylesStart = input.u32(poolOffset + 24)
        val utf8 = flags and UTF8_FLAG != 0

        val original = decodeStrings(input, poolOffset)
        require(original.size == stringCount)
        val updated = original.map { value ->
            replacements.entries.fold(value) { current, entry ->
                current.replace(entry.key, entry.value)
            }
        }

        val stringData = ByteArrayOutputStream()
        val offsets = IntArray(stringCount)
        updated.forEachIndexed { index, value ->
            offsets[index] = stringData.size()
            if (utf8) stringData.writeUtf8String(value) else stringData.writeUtf16String(value)
        }
        while (stringData.size() % 4 != 0) stringData.write(0)

        val oldStylesOffset = if (styleCount > 0) stylesStart else oldChunkSize
        val styles = input.copyOfRange(poolOffset + oldStylesOffset, poolOffset + oldChunkSize)
        val newStylesStart = if (styleCount > 0) stringsStart + stringData.size() else 0
        val newChunkSize = stringsStart + stringData.size() + styles.size

        val rebuiltPool = ByteArrayOutputStream(newChunkSize).apply {
            write(input, poolOffset, stringsStart)
            write(stringData.toByteArray())
            write(styles)
        }.toByteArray()

        offsets.forEachIndexed { index, value ->
            rebuiltPool.putU32(headerSize + index * 4, value)
        }
        rebuiltPool.putU32(4, newChunkSize)
        rebuiltPool.putU32(24, newStylesStart)

        val output = ByteArrayOutputStream(input.size - oldChunkSize + newChunkSize).apply {
            write(input, 0, poolOffset)
            write(rebuiltPool)
            write(input, poolOffset + oldChunkSize, input.size - poolOffset - oldChunkSize)
        }.toByteArray()
        output.putU32(4, output.size)
        return output
    }

    private fun decodeStrings(input: ByteArray, poolOffset: Int): List<String> {
        val headerSize = input.u16(poolOffset + 2)
        val stringCount = input.u32(poolOffset + 8)
        val flags = input.u32(poolOffset + 16)
        val stringsStart = input.u32(poolOffset + 20)
        val utf8 = flags and UTF8_FLAG != 0
        return List(stringCount) { index ->
            val relativeOffset = input.u32(poolOffset + headerSize + index * 4)
            val start = poolOffset + stringsStart + relativeOffset
            if (utf8) input.readUtf8String(start) else input.readUtf16String(start)
        }
    }

    private fun ByteArray.readUtf8String(offset: Int): String {
        var cursor = offset
        cursor += readLength8(cursor).second
        val (byteLength, byteLengthSize) = readLength8(cursor)
        cursor += byteLengthSize
        return String(this, cursor, byteLength, StandardCharsets.UTF_8)
    }

    private fun ByteArray.readUtf16String(offset: Int): String {
        val (length, prefixSize) = readLength16(offset)
        return String(this, offset + prefixSize, length * 2, StandardCharsets.UTF_16LE)
    }

    private fun ByteArray.readLength8(offset: Int): Pair<Int, Int> {
        val first = this[offset].toInt() and 0xff
        return if (first and 0x80 == 0) {
            first to 1
        } else {
            (((first and 0x7f) shl 8) or (this[offset + 1].toInt() and 0xff)) to 2
        }
    }

    private fun ByteArray.readLength16(offset: Int): Pair<Int, Int> {
        val first = u16(offset)
        return if (first and 0x8000 == 0) {
            first to 2
        } else {
            (((first and 0x7fff) shl 16) or u16(offset + 2)) to 4
        }
    }

    private fun ByteArrayOutputStream.writeUtf8String(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        writeLength8(value.length)
        writeLength8(bytes.size)
        write(bytes)
        write(0)
    }

    private fun ByteArrayOutputStream.writeUtf16String(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_16LE)
        writeLength16(value.length)
        write(bytes)
        write(0)
        write(0)
    }

    private fun ByteArrayOutputStream.writeLength8(length: Int) {
        require(length <= 0x7fff) { "Manifest string is too long." }
        if (length > 0x7f) {
            write((length shr 8) or 0x80)
            write(length and 0xff)
        } else {
            write(length)
        }
    }

    private fun ByteArrayOutputStream.writeLength16(length: Int) {
        if (length > 0x7fff) {
            writeU16((length shr 16) or 0x8000)
            writeU16(length and 0xffff)
        } else {
            writeU16(length)
        }
    }

    private fun ByteArrayOutputStream.writeU16(value: Int) {
        write(value and 0xff)
        write((value shr 8) and 0xff)
    }

    private fun ByteArray.u16(offset: Int): Int =
        (this[offset].toInt() and 0xff) or ((this[offset + 1].toInt() and 0xff) shl 8)

    private fun ByteArray.u32(offset: Int): Int =
        u16(offset) or (u16(offset + 2) shl 16)

    private fun ByteArray.putU32(offset: Int, value: Int) {
        this[offset] = value.toByte()
        this[offset + 1] = (value shr 8).toByte()
        this[offset + 2] = (value shr 16).toByte()
        this[offset + 3] = (value shr 24).toByte()
    }
}
