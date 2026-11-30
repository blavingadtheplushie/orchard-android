package ink.blavingad.orchard.ui;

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
public final class RootViewModel_Factory implements Factory<RootViewModel> {
  private final Provider<AccountRepository> accountRepositoryProvider;

  private RootViewModel_Factory(Provider<AccountRepository> accountRepositoryProvider) {
    this.accountRepositoryProvider = accountRepositoryProvider;
  }

  @Override
  public RootViewModel get() {
    return newInstance(accountRepositoryProvider.get());
  }

  public static RootViewModel_Factory create(
      Provider<AccountRepository> accountRepositoryProvider) {
    return new RootViewModel_Factory(accountRepositoryProvider);
  }

  public static RootViewModel newInstance(AccountRepository accountRepository) {
    return new RootViewModel(accountRepository);
  }
}
