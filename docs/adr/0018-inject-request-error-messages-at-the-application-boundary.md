# Inject request error messages at the application boundary

The shared request package classifies failures and delegates message resolution and feedback to the consuming application. Admin and Mobile use their own current locale and UI component, so locale changes affect subsequent errors.

This keeps request mechanics reusable without coupling Mobile to Admin localization or presentation.
