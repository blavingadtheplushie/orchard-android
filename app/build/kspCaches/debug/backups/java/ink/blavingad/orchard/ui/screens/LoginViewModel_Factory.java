package ink.blavingad.orchard.ui.screens;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import ink.blavingad.orchard.data.AccountRepository;
import ink.blavingad.orchard.data.remote.ApiFactory;
import javax.annotation.processing.Generated;

@ScopeMetadata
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
public final class LoginViewModel_Factory implements Factory<LoginViewModel> {
  private final Provider<ApiFactory> apiFactoryProvider;

  private final Provider<AccountRepository> accountRepositoryProvider;

  private LoginViewModel_Factory(Provider<ApiFactory> apiFactoryProvider,
      Provider<AccountRepository> accountRepositoryProvider) {
    this.apiFactoryProvider = apiFactoryProvider;
    this.accountRepositoryProvider = accountRepositoryProvider;
  }

  @Override
  public LoginViewModel get() {
    return newInstance(apiFactoryProvider.get(), accountRepositoryProvider.get());
  }

  public static LoginViewModel_Factory create(Provider<ApiFactory> apiFactoryProvider,
      Provider<AccountRepository> accountRepositoryProvider) {
    return new LoginViewModel_Factory(apiFactoryProvider, accountRepositoryProvider);
  }

  public static LoginViewModel newInstance(ApiFactory apiFactory,
      AccountRepository accountRepository) {
    return new LoginViewModel(apiFactory, accountRepository);
  }
}
