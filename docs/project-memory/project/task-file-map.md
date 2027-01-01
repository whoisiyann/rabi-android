# Task to file map

Android paths below start at `app/src/main/java/com/rabicheck/app/` unless indicated.
Use the same package under `test`, `testDebug` or `androidTest` to find test classes.

| Area | Start here | Check |
| --- | --- | --- |
| Launch and navigation | MainActivity.kt, app/src/main/res/navigation/onboarding.xml | LauncherTest, OnboardingTest |
| Town and location | di/TownDirectoryFactory.kt, data/location/TownMatcher.kt, data/repository/RemoteTownRepository.kt | TownDirectoryFactoryTest, LocationViewModelTest |
| Home and timer | ui/home/HomeFragment.kt, viewmodel/home/QuickActionsViewModel.kt | HomeViewModelTest, QuickActionsViewModelTest |
| Draft | ui/home/AskRabiFragment.kt, viewmodel/home/AskDraftViewModel.kt | Verify draft, Back and no send |
| First aid and guide | ui/onboarding/FirstAidFragment.kt, ui/guide/GuideTopicFragment.kt | OnboardingTest, PostsTest |
| Preview boundaries | debug UI and viewmodel packages, release/ui/checker/FirstAidFallback.kt, main and debug wound_care.xml | CheckerViewModelTest, WoundCareViewModelTest, release build |
| Directory | data/remote/SupabaseCenterSource.kt, data/repository/CenterRepository.kt, viewmodel/centers/CenterListViewModel.kt | CenterRepositoryTest, CenterListViewModelTest |
| Map and route | ui/centers/MapSession.kt, ui/centers/ClinicActionDialog.kt, data/remote/OsrmClient.kt | MapSessionTest, OsrmClientTest, CenterListTest |
| Health Office | data/remote/SupabasePostsSource.kt, data/repository/PostsRepository.kt, ui/posts/PostsFragment.kt | PostsRepositoryTest, PostsViewModelTest |
| Database | supabase/migrations/, database/review/, database/generate-erd.mjs | supabase/tests/database/, local ERD check |
| Design | app/src/main/res/layout/, values/, values-night/, values-b+fil/ | Design system ([DESIGN_SYSTEM.md](../../DESIGN_SYSTEM.md)), Centers ([CENTERS_PARITY.md](../../CENTERS_PARITY.md)) |

Check `docs/Testing.md` for opt-in arguments and the device matrix.
