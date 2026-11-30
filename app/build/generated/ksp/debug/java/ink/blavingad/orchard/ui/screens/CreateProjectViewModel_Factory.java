package ink.blavingad.orchard.ui.screens;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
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
public final class CreateProjectViewModel_Factory implements Factory<CreateProjectViewModel> {
  private final Provider<ApiFactory> apiFactoryProvider;

  private CreateProjectViewModel_Factory(Provider<ApiFactory> apiFactoryProvider) {
    this.apiFactoryProvider = apiFactoryProvider;
  }

  @Override
  public CreateProjectViewModel get() {
    return newInstance(apiFactoryProvider.get());
  }

  public static CreateProjectViewModel_Factory create(Provider<ApiFactory> apiFactoryProvider) {
    return new CreateProjectViewModel_Factory(apiFactoryProvider);
  }

  public static CreateProjectViewModel newInstance(ApiFactory apiFactory) {
    return new CreateProjectViewModel(apiFactory);
  }
}
