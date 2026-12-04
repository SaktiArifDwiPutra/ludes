package com.personalfinance.placeholder.di

import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.BcaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.BriNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.DanaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.GoPayNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.MandiriNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.OvoNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.SeaBankNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.ShopeePayNotificationParser
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationParserModule {

    @Binds
    @IntoSet
    abstract fun bindBcaParser(impl: BcaNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindSeaBankParser(impl: SeaBankNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindMandiriParser(impl: MandiriNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindBriParser(impl: BriNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindGoPayParser(impl: GoPayNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindDanaParser(impl: DanaNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindOvoParser(impl: OvoNotificationParser): NotificationParser

    @Binds
    @IntoSet
    abstract fun bindShopeePayParser(impl: ShopeePayNotificationParser): NotificationParser
}

