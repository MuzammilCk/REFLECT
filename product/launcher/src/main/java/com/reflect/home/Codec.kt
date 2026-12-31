package com.reflect.home

import java.io.*
import java.security.MessageDigest

// One small atomic configuration. No icons, grants, authentication, usage or undo snapshots.
object Codec {
    private const val VERSION = 1
    private const val LAYOUT_VERSION = 1
    private const val LIMIT = 8 * 1024 * 1024

    fun encode(book: Book): ByteArray {
        book.validate()
        val bytes = ByteArrayOutputStream()
        with(DataOutputStream(bytes)) {
            writeInt(VERSION)
            writeUTF(book.appearance.name)
            writeUTF(book.active?.name.orEmpty())
            writeInt(book.items.size)
            for (item in book.items.values) {
                writeUTF(item.id)
                writeUTF(item.label)
                writeUTF(item.alias)
                writeUTF(item.defaultId.orEmpty())
                writeInt(item.refs.size)
                for (ref in item.refs) {
                    writeUTF(ref.id)
                    writeUTF(ref.kind.name)
                    writeUTF(ref.target)
                    writeUTF(ref.provider)
                    writeLong(ref.profile)
                    writeUTF(ref.action)
                }
                writeInt(item.members.size)
                item.members.forEach(::writeUTF)
                require(bytes.size() <= LIMIT)
            }
            writeInt(book.layouts.size)
            for ((space,layout) in book.layouts) {
                writeUTF(space.name)
                writeInt(LAYOUT_VERSION)
                writeBoolean(layout.left)
                layout.seats.forEach { writeUTF(it.orEmpty()) }
            }
            writeInt(book.policies.size)
            for ((key,flags) in book.policies) {
                writeUTF(key)
                writeInt(flags.size)
                flags.forEach { writeUTF(it.name) }
            }
        }
        val data = bytes.toByteArray()
        require(data.size <= LIMIT)
        return MessageDigest.getInstance("SHA-256").digest(data) + data
    }

    fun decode(bytes: ByteArray): Book {
        require(bytes.size in 36..(LIMIT+32))
        val data = bytes.copyOfRange(32,bytes.size)
        require(MessageDigest.getInstance("SHA-256").digest(data).contentEquals(bytes.copyOf(32)))
        return with(DataInputStream(ByteArrayInputStream(data))) {
            fun count(max: Int) = readInt().also { require(it in 0..max) }
            require(readInt() == VERSION)
            val appearance = Appearance.valueOf(readUTF())
            val active = readUTF().takeIf(String::isNotEmpty)?.let { Space.valueOf(it) }
            val items = linkedMapOf<String, Item>()
            repeat(count(10000)) {
                val id = readUTF()
                val label = readUTF()
                val alias = readUTF()
                val primary = readUTF().ifEmpty { null }
                val refs = List(count(32)) {
                    val refId = readUTF()
                    Ref(Kind.valueOf(readUTF()), readUTF(), readUTF(), readLong(), readUTF(), refId)
                }
                val members = List(count(10000)) { readUTF() }
                require(items.put(id,Item(label,refs,id,primary,alias,members)) == null)
            }
            val layouts = mutableMapOf<Space,Layout>()
            repeat(count(Space.entries.size)) {
                val space = Space.valueOf(readUTF())
                require(readInt() == LAYOUT_VERSION)
                val left = readBoolean()
                require(layouts.put(space,Layout(List(9) { readUTF().ifEmpty { null } },left)) == null)
            }
            val policies = mutableMapOf<String,Set<Boundary>>()
            repeat(count(50000)) {
                val key = readUTF()
                val flags = List(count(Boundary.entries.size)) { Boundary.valueOf(readUTF()) }
                require(policies.put(key, flags.toSet()) == null)
            }
            require(available() == 0)
            Book(items,layouts,active,appearance,policies).validate()
        }
    }
}
