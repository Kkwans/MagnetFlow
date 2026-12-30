package com.magnetflow.core.torrent.di

import com.magnetflow.core.metadata.TorrentMetadataFetcher
import com.magnetflow.core.torrent.TorrentEngine
import com.magnetflow.core.torrent.TorrentEngineRouter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TorrentModule {
    @Binds
    @Singleton
    abstract fun bindTorrentEngine(impl: TorrentEngineRouter): TorrentEngine

    @Binds
    @Singleton
    abstract fun bindTorrentMetadataFetcher(impl: TorrentEngineRouter): TorrentMetadataFetcher
}
