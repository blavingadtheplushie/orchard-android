package ink.blavingad.orchard.data.remote;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import ink.blavingad.orchard.data.AccountRepository;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata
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
public final class ApiFactory_Factory implements Factory<ApiFactory> {
  private final Provider<AccountRepository> accountRepositoryProvider;

  private ApiFactory_Factory(Provider<AccountRepository> accountRepositoryProvider) {
    this.accountRepositoryProvider = accountRepositoryProvider;
  }

  @Override
  public ApiFactory get() {
    return newInstance(accountRepositoryProvider.get());
  }

  public static ApiFactory_Factory create(Provider<AccountRepository> accountRepositoryProvider) {
    return new ApiFactory_Factory(accountRepositoryProvider);
  }

  public static ApiFactory newInstance(AccountRepository accountRepository) {
    return new ApiFactory(accountRepository);
  }
}
