package com.example.vamospues.data.remote.calendar

import com.google.gson.annotations.SerializedName

data class CalendarResponseDto(
    @SerializedName("meta") val meta: CalendarMetaDto?,
    @SerializedName("response") val response: CalendarResponseBodyDto?,
)

data class CalendarMetaDto(
    @SerializedName("code") val code: Int?,
    @SerializedName("error_type") val errorType: String?,
    @SerializedName("error_detail") val errorDetail: String?,
)

data class CalendarResponseBodyDto(
    @SerializedName("holidays") val holidays: List<CalendarHolidayDto?>?,
)

data class CalendarHolidayDto(
    @SerializedName("name") val name: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("country") val country: CalendarCountryDto?,
    @SerializedName("date") val date: CalendarDateDto?,
    @SerializedName("type") val type: List<String?>?,
    @SerializedName("primary_type") val primaryType: String?,
)

data class CalendarCountryDto(
    @SerializedName("id") val id: String?,
    @SerializedName("name") val name: String?,
)

data class CalendarDateDto(
    @SerializedName("iso") val iso: String?,
    @SerializedName("datetime") val datetime: CalendarDatePartsDto?,
)

data class CalendarDatePartsDto(
    @SerializedName("year") val year: Int?,
    @SerializedName("month") val month: Int?,
    @SerializedName("day") val day: Int?,
)
