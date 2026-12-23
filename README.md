# 365cycle HR

Shows the heart rate and zone of up to 6 runners on one page of a Hammerhead Karoo 2 and 3.
Listens directly to ANT+ and Bluetooth heart rate straps. ANT+ needs the ANT+ Plugins Service on the Karoo.

It also adds optional data fields with the Karoo's own speed as pace in min/km: current pace, average pace and lap pace.

<img width="480" height="800" alt="app-multipleHR" src="https://github.com/user-attachments/assets/e1c78052-5cff-417a-8a37-b9bd7ffe599a" />  <img width="480" height="800" alt="app-multipleHR-profile" src="https://github.com/user-attachments/assets/e96235ef-6ea5-46c8-bf73-29b5b25256e8" />

<img width="480" height="800" alt="app-on-profile" src="https://github.com/user-attachments/assets/65626e7d-7c4b-45b5-be32-b6c97664743c" /> <img width="480" height="800" alt="app-succesfullyinstalled" src="https://github.com/user-attachments/assets/8e78f4e9-6361-47e9-b4b7-ba7b815878c3" />





- `./build.sh` builds `365cycle-HR.apk` (Ubuntu 24.04, packages listed in the script)
- `./test.sh` runs the connection, zone and drawing code against simulated straps

Main files, in `src/main/java/nl/cycle365/hr`:

- `HrHub` finds straps, connects, reconnects
- `KarooLink` the heart rate the Karoo itself is using
- `KarooConnection` gets data from the Karoo, used by `KarooLink` and `PaceSource`
- `Pace` turns speed into m:ss per kilometre
- `AntStraps` the ANT+ side, through Garmin's plugin library
- `BoardRenderer` draws the tiles
- `Zones` zone calculation; the percentages of max HR are at the top
- `PackExtension` the data fields for ride pages
- `LicenseActivity` what is allowed and what is not, shown in the app

`build.sh` creates a signing key, `packhr.keystore`, if there is none. Keep it, and keep it private: an update only
installs over the existing app when signed with the same key. It is left out of git on purpose.
Raise `versionCode` and `versionName` in `AndroidManifest.xml` for each update.

## License

Copyright (c) 2026 365cycle.nl

- Free to use, change and share.
- Not for sale: nobody may sell this app or a changed version of it.
- Trainers and coaches are welcome to use it in their paid work.

The terms are in [LICENSE](LICENSE): Apache License 2.0 with the Commons Clause and two additional terms.
The source is available to everyone, but because selling is not allowed this is not "open source" in the official sense.

### Parts made by others

The interface files in `src/main/aidl` are from hammerheadnav/karoo-ext, Copyright SRAM LLC, Apache License 2.0.

`libs/antpluginlib_3-9-0.jar` and `libs/antlib_4-16-0.jar` are Garmin Canada's ANT libraries, ANT+ Shared Source License.
The typeface is IBM Plex Sans Condensed, SIL Open Font License.
Their licenses are in `src/main/assets` and inside the APK.
