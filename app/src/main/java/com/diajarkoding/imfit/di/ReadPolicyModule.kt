package com.diajarkoding.imfit.di

import com.diajarkoding.imfit.BuildConfig
import com.diajarkoding.imfit.core.config.ReadPolicy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object ReadPolicyModule {
    @Provides
    fun provideReadPolicy(): ReadPolicy = ReadPolicy(serverFirstReads = BuildConfig.SERVER_FIRST_READS)
}
