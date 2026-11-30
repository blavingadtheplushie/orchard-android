package ink.blavingad.orchard.ui.screens;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import ink.blavingad.orchard.data.AccountRepository;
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
public final class AccountsViewModel_Factory implements Factory<AccountsViewModel> {
  private final Provider<AccountRepository> accountRepositoryProvider;

  private AccountsViewModel_Factory(Provider<AccountRepository> accountRepositoryProvider) {
    this.accountRepositoryProvider = accountRepositoryProvider;
  }

  @Override
  public AccountsViewModel get() {
    return newInstance(accountRepositoryProvider.get());
  }

  public static AccountsViewModel_Factory create(
      Provider<AccountRepository> accountRepositoryProvider) {
    return new AccountsViewModel_Factory(accountRepositoryProvider);
  }

  public static AccountsViewModel newInstance(AccountRepository accountRepository) {
    return new AccountsViewModel(accountRepository);
  }
}
