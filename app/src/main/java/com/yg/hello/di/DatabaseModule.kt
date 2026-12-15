package com.yg.hello.di

import android.content.Context
import com.yg.hello.data.AppDatabase
import com.yg.hello.data.CounterDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDao(@ApplicationContext context: Context): CounterDao =
        AppDatabase.get(context).counterDao()
}
