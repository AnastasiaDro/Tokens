package com.cerebus.tokens.reinforcement_photo.di

import com.cerebus.tokens.reinforcement_photo.ReinforcementPhotoMediatorImpl
import com.cerebus.tokens.reinforcement_photo.api.ReinforcementPhotoMediator
import com.cerebus.tokens.reinforcement_photo.presentation.ChangePhotoViewModel
import org.koin.dsl.module
import org.koin.core.module.dsl.viewModel
import org.koin.android.ext.koin.androidContext
import com.cerebus.tokens.reinforcement_photo.PhotoFiles
import com.cerebus.tokens.reinforcement_photo.AndroidPhotoFiles
import presentation.photo.PhotoNavigator

val reinforcementModule = module {
    single<ReinforcementPhotoMediator> { ReinforcementPhotoMediatorImpl() }
    single<PhotoFiles> { AndroidPhotoFiles(androidContext()) }
    factory { PhotoNavigator() }
    viewModel { ChangePhotoViewModel(get(), get(), get(), get()) }
}
