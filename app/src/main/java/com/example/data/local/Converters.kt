package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.MessageSender
import com.example.data.model.RecoveryState
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromLocalDate(date: LocalDate?): String? = date?.toString()

    @TypeConverter
    fun toLocalDate(str: String?): LocalDate? = str?.let { LocalDate.parse(it) }

    @TypeConverter
    fun fromInstant(instant: Instant?): Long? = instant?.toEpochMilli()

    @TypeConverter
    fun toInstant(millis: Long?): Instant? = millis?.let { Instant.ofEpochMilli(it) }

    @TypeConverter
    fun fromRecoveryState(state: RecoveryState?): String? = state?.name

    @TypeConverter
    fun toRecoveryState(str: String?): RecoveryState? = str?.let { RecoveryState.valueOf(it) }

    @TypeConverter
    fun fromMessageSender(sender: MessageSender?): String? = sender?.name

    @TypeConverter
    fun toMessageSender(str: String?): MessageSender? = str?.let { MessageSender.valueOf(it) }
}
