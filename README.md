# Login

Login app is responsible for displaying a login screen on a device that
has been set up before (has gone through Setup Wizard).

Login screen allows humans to select an OS level user and switch to it. Humans can then log into
that user by authenticating themselves.

Login app declares itself as a `HOME` activity, and a `LAUNCHER_APP` with a fairly high priority
(see its `AndroidManifest.xml`). Therefore, installing this app in `user0` makes it the first thing
that is shown when a device boots up (or switches to `user0`). OEMs and system integrators should
ensure that they are using
`target/product/sysconfig/preinstalled-packages-platform-hsu-as-login.xml` to automatically
pre-install Login app in the `SYSTEM` `user-type`.

Login app gets built in the `system_ext` partition and gives itself a bunch of required permissions
that can be found in `com.android.login.xml` in this repo.

## Code Structure

Login app's default Activity is
`app/src/main/java/com/android/login/LoginLauncherActivity.kt`.
This is the "View" in MVVM (Model - View - ViewModel).

ViewModels are in
`app/src/main/java/com/android/login/ui` and are
suffixed with "ViewModel", e.g. `PersonaViewModel.kt`.

### Tests

Login app's unit tests use the Robolectric framework and are available
in the `app/src/test` directory.

Instrumentation / UI tests are available at `app/src/androidTest`.

See the next section for instructions on how to run the tests.

### Dependency Injection

Login app uses Hilt for dependency injection (DI).

DI modules are available at
`app/src/main/java/com/android/login/modules`.

Tip: If you are searching for the instantiation point of a particular
class, it may be useful to `grep` that class's name inside this
directory. Alternatively, if you are using Android Studio for Platform
(ASfP), it can automatically guide you to the correct `@Provides`
method.

## Running Tests

Tip - most of these commands are available as a `.justfile` at the root
of this repo. Consider installing https://just.systems/ from your OS's
package manager.

### Unit Tests

Login app uses Robolectric tests.

They can be run using -

```
atest AospLoginRoboTests
```

### On device tests

#### Preconditions

1. Build the latest image.
   ```
   m
   ```
1. Launch an emulator.
   ```
   cvd start --report_anonymous_usage_stats=y
   ```
1. Make sure that you are in user 0.
   ```
   adb shell am get-current-user
   ```
   should return 0. If not, sign out to get back to the login screen.

Note - you may have more than one device connected via adb. In that case, you need to pass the
device you want to use as `-s <device:port>` in any `adb` or `atest` command. Alternatively, you can
set the `ANDROID_SERIAL` environment variable like so -

```
export ANDROID_SERIAL=0.0.0.0:6520
```

#### UI Tests

To run these tests locally -

1. Follow the preconditions from above.
2. Run the tests, by pointing to the emulator.
   ```
   atest AospLoginUiTests
   ```
