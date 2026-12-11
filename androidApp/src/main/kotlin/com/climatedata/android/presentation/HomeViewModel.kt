package com.climatedata.android.presentation

import androidx.lifecycle.ViewModel
import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.usecase.GetAppInfo

// La lettura è locale e sincrona: non richiede loading, retry o uno stream di stato.
class HomeViewModel(getAppInfo: GetAppInfo) : ViewModel() {
    val info: AppInfo = getAppInfo.execute()
}
