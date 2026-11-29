# Dwellora privacy and local data

Dwellora 0.4.0 stores project briefs, authored plans, construction records, costs, photographs and their alignment settings, maintenance schedules, drafts, manually entered sun-study coordinates/date/bearing, and AR reference-image settings in the Android application's private local storage. No account, application backend, advertising SDK or application analytics service is implemented. The merged application manifest removes Internet permission.

## User-controlled access

- **Camera:** requested only after the explicit AR start action. Camera frames are used by ARCore for tracking/rendering. Dwellora does not record or save the feed. AR is optional and a camera-free 3D studio remains available.
- **Notifications:** requested when maintenance notifications are enabled in Settings. Daily checks are deferrable; due items remain in Build. Lock-screen notification content does not include project names, room names, costs or images.
- **Documents/photos:** chosen through Android's document picker. Newly selected images are resized, oriented and flattened into private JPEG copies. Restored backups retain their contained image files. No broad photo-library/storage permission is required.
- **Sun study:** site coordinates are entered manually and calculated on the device. No location permission, geocoding, weather or solar API is requested. Coordinates become part of saved plans, milestones and project backups.
- **Photo alignment:** suggestions are calculated locally from small edge samples. No image or analysis result is sent to a service. Saved transforms reference the selected dream/reality photo pair.
- **Exports:** the user selects a document-provider destination. ZIPs can contain the plan, site records and selected private images. A chosen provider may itself synchronize files; Dwellora does not upload them through a backend.

## ARCore

Google supplies ARCore functionality through Google Play Services for AR, subject to the current [Google Terms of Service](https://policies.google.com/terms), [Google Privacy Policy](https://policies.google.com/privacy) and [ARCore terms](https://developers.google.com/ar/develop/terms). The AR setup screen explains this before camera entry and links the terms/privacy information.

Dwellora disables cloud anchors and geospatial mode. Local reference registration stores an image, its measured printed width and the model's scale/rotation. It does not persist a native camera frame, geographic position or cloud anchor. Recognising that same physical image in a later session establishes a new local tracking origin. Google Play Services behavior is governed by Google's policies independently of Dwellora's application storage.

## Retention and removal

Deleting a project cascades its database records and cleans known private assets. Background collection removes old unreferenced images only after a 24-hour recovery grace period, while preserving saved plans, milestones, photographs, AR references and all draft-history references. Unreadable references stop collection.

Uninstalling clears local app data. Android cloud/device backup of the private database/media is disabled. Portable exports remain wherever the user saved them and must be removed there separately. ZIP, CSV, PDF and OBJ exports are **not encrypted**. The app uses Android's private-storage sandbox; no additional application-level encryption is implemented.

Before public distribution, the publisher must configure support/contact information and review store declarations against the final packaged SDKs and release behavior. This document describes the implemented version; it is not a claim of completed store review.
