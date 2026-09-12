# Keep Mobile independent from Admin application infrastructure

Mobile owns its Vue/Vant UI, static routes, preferences, localization, and build setup within the shared workspace. UI-independent request and utility packages are shared; Admin-specific layouts, stores, navigation, and dynamic messages are not dependencies of Mobile.

This accepts some separate application setup to avoid coupling Customer interactions to the Admin shell. Mobile derives its login prompt from the current route and authentication state instead of using Admin's backend-generated navigation or redirect guards.
