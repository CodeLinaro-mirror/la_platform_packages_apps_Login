# Default recipe to display help information.
default:
  @just --list

# Build the Login app and image.
build:
  m

# Create a new Cuttlefish instance.
create-vm:
  cvd create --report_anonymous_usage_stats=y --config=desktop

# Restart Cuttlefish.
restart-vm:
  cvd stop && cvd start --report_anonymous_usage_stats=y --config=desktop

# Reload latest changes into Cuttlefish.
reload-vm: build restart-vm

# Run unit tests.
test-unit:
  atest AospLoginRoboTests

# Run UI tests.
test-ui: reload-vm
  adb shell am switch-user 0
  atest -s 0.0.0.0:6520 AospLoginUiTests

# Run all tests.
test-all: test-unit test-ui

# Just upload the CL please (without running tests).
upload-please:
  repo upload -y --current-branch .

# Upload CL.
upload: test-all upload-please
