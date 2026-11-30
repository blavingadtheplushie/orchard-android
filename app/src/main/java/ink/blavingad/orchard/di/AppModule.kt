package ink.blavingad.orchard.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ink.blavingad.orchard.data.AccountRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun accountRepository(@ApplicationContext context: Context): AccountRepository =
        AccountRepository(context)
}
