package ink.blavingad.orchard.di;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import ink.blavingad.orchard.data.AccountRepository;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class AppModule_AccountRepositoryFactory implements Factory<AccountRepository> {
  private final Provider<Context> contextProvider;

  private AppModule_AccountRepositoryFactory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public AccountRepository get() {
    return accountRepository(contextProvider.get());
  }

  public static AppModule_AccountRepositoryFactory create(Provider<Context> contextProvider) {
    return new AppModule_AccountRepositoryFactory(contextProvider);
  }

  public static AccountRepository accountRepository(Context context) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.accountRepository(context));
  }
}
