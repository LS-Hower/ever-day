package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate

/**
 * 一条打卡记录（需求 §7、规范 §4）。
 *
 * [user] 是设备标识 deviceId，不是 me/peer 角色名：角色名在交换数据包时会左右颠倒。
 */
data class Record(
    val user: String,
    val date: LocalDate,
    val checkedAt: Instant,
    val tzOffsetMinutes: Int,
    val resetOffsetMinutes: Int,
)
