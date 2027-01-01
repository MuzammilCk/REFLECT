package com.reflect.home

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal data class WidgetKey(val pkg: String, val receiver: String, val serial: Long)
internal data class WidgetSlot(
    val id: Int,
    val key: WidgetKey,
    val height: Int = 0, // dp, zero uses the provider's default
    val width: Int = 0, // dp, zero fills available width
    val pending: Boolean = true
)

internal data class WidgetInventory(val slots: List<WidgetSlot>, val uncertain: Boolean)

/**
 * One installation-local host. All calls, including allocation
 * and removal, run on the same serial executor. A bad/newer ledger is never reset.
 */
internal class WidgetState(directory: File) {
    private val file = File(directory, "widgets")
    private val temp = File(directory, "widgets.new")

    private fun read(): List<WidgetSlot> {
        if (Files.notExists(file.toPath())) return emptyList()
        return DataInputStream(file.inputStream().buffered()).use { input ->
            check(input.readInt() == 1)
            val count = input.readInt()
            check(count >= 0 && count <= file.length() / 25)
            val slots = List(count) {
                val id = input.readInt()
                val key = WidgetKey(input.readUTF(), input.readUTF(), input.readLong())
                WidgetSlot(id, key, input.readInt(), input.readInt(), input.readBoolean())
            }
            check(input.read() == -1)
            check(slots.map { it.id }.distinct().size == count)
            check(slots.all { it.id > 0 && it.key.serial >= 0 && it.key.pkg.isNotBlank() &&
                it.key.receiver.isNotBlank() && it.height >= 0 && it.width >= 0 })
            slots
        }
    }

    private fun write(slots: List<WidgetSlot>) {
        FileOutputStream(temp).use { stream ->
            val output = DataOutputStream(stream.buffered())
            output.writeInt(1)
            output.writeInt(slots.size)
            for (slot in slots) {
                output.writeInt(slot.id)
                output.writeUTF(slot.key.pkg)
                output.writeUTF(slot.key.receiver)
                output.writeLong(slot.key.serial)
                output.writeInt(slot.height)
                output.writeInt(slot.width)
                output.writeBoolean(slot.pending)
            }
            output.flush()
            stream.fd.sync()
        }
        Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun inspect(owned: IntArray): WidgetInventory {
        val slots = read()
        // An unknown ID could represent a previously saved widget whose ledger
        // was lost. Neither a crash nor an empty file proves it is disposable.
        val recorded = slots.mapTo(mutableSetOf()) { it.id }
        return WidgetInventory(slots, owned.any { it !in recorded })
    }

    fun reserve(key: WidgetKey, owned: IntArray, allocate: () -> Int): WidgetSlot {
        val (slots, uncertain) = inspect(owned)
        check(!uncertain) { "Widget ownership needs recovery" }
        val slot = WidgetSlot(allocate(), key)
        check(slot.id > 0 && slots.none { it.id == slot.id })
        write(slots + slot)
        return slot
    }

    fun change(expected: WidgetSlot, updated: WidgetSlot) {
        val slots = read().toMutableList()
        val index = slots.indexOf(expected)
        check(index >= 0 && updated.id == expected.id && updated.key == expected.key)
        slots[index] = updated
        write(slots)
    }

    // Release only known, abandoned reservations. If release fails, keep the
    // evidence to retry. An incomplete scan must not erase even a pending entry.
    fun reconcile(owned: IntArray, keep: WidgetSlot?, release: (Int) -> Unit): WidgetInventory {
        val inventory = inspect(owned)
        if (inventory.uncertain) return inventory
        val (abandoned, retained) = inventory.slots.partition {
            it.pending && it != keep && it.id in owned
        }
        if (abandoned.isEmpty()) return inventory
        abandoned.forEach { release(it.id) }
        write(retained)
        return WidgetInventory(retained, false)
    }
}
