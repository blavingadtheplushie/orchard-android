package ink.blavingad.orchard.ui.screens;

import androidx.lifecycle.SavedStateHandle;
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
public final class AppDetailViewModel_Factory implements Factory<AppDetailViewModel> {
  private final Provider<SavedStateHandle> savedStateHandleProvider;

  private final Provider<ApiFactory> apiFactoryProvider;

  private AppDetailViewModel_Factory(Provider<SavedStateHandle> savedStateHandleProvider,
      Provider<ApiFactory> apiFactoryProvider) {
    this.savedStateHandleProvider = savedStateHandleProvider;
    this.apiFactoryProvider = apiFactoryProvider;
  }

  @Override
  public AppDetailViewModel get() {
    return newInstance(savedStateHandleProvider.get(), apiFactoryProvider.get());
  }

  public static AppDetailViewModel_Factory create(
      Provider<SavedStateHandle> savedStateHandleProvider,
      Provider<ApiFactory> apiFactoryProvider) {
    return new AppDetailViewModel_Factory(savedStateHandleProvider, apiFactoryProvider);
  }

  public static AppDetailViewModel newInstance(SavedStateHandle savedStateHandle,
      ApiFactory apiFactory) {
    return new AppDetailViewModel(savedStateHandle, apiFactory);
  }
}
