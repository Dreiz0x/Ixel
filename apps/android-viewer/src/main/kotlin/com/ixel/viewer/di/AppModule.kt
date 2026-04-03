package com.ixel.viewer.di

import com.ixel.viewer.data.IxelApiClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideIxelApiClient(): IxelApiClient = IxelApiClient()
}
