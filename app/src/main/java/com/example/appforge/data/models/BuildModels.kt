package com.example.appforge.data.models

import com.google.gson.annotations.SerializedName

data class BuildRequest(
    @SerializedName("source_code") val sourceCode: String,
    @SerializedName("app_name") val appName: String = "Generated App"
)
