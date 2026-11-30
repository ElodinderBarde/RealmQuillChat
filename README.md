# RealmQuill Spiel-Chat (Android)

Native Android-App für die Spieler. Sie nutzt den Chat des RealmQuill-Backends
(`/api/chat/public`, siehe `dnd_tool-clean/docs/CHAT.md`). Der Spielleiter arbeitet weiter in der Web-App
(Seite **Chat**, `/chat-manager`).

## Funktionen

- **Profil:** Der Name wird einmal festgelegt und gilt für alle Räume ("Name ändern" gilt nur für spätere
  Beitritte). Kein Konto auf dem Server: jeder Raum hat einen eigenen Zugang (Token).
- **Mehrere Räume:** Raumliste mit Zähler für neue Nachrichten. Beitreten nur mit dem Code. Der Server ist fest
  eingebaut (`https://realmquill.com`). "Räume" führt zurück zur Liste, die Verbindung bleibt offen.
- **Chats im Raum:** Reiter "Raum" (an alle) und ein Reiter pro privatem Chat. "+ PM" öffnet einen 1:1-Chat
  (eine Person) oder einen Gruppen-Chat (mehrere). Der Chat ergibt sich aus Absender und Empfängern, gleiche
  Teilnehmer = gleicher Chat (`usecase/ChatThreads.kt`, dieselben Regeln wie die Web-App). Nachrichten des
  Spielleiters haben einen farbigen Rahmen.
- **Bilder vom Spielleiter:** Karten und NPC-Bilder. Ein Tippen zeigt das Bild gross.
  - Zoomen und Verschieben: mit zwei Fingern.
  - Doppeltippen: zurück zur ganzen Ansicht.
  - Tippen: Bild schliessen.
- **Push:** Neue Nachrichten kommen sofort. Nach einem Unterbruch (WLAN, Standby) verbindet die App neu und
  lädt die verpassten Nachrichten.
- **Hintergrund:** Solange das Gerät in mindestens einem Raum ist, hält ein Vordergrunddienst eine Verbindung
  pro Raum offen. Eine leise Benachrichtigung zeigt den Stand ("2 von 2 Räumen verbunden"). Ist die App nicht
  sichtbar, meldet eine Benachrichtigung jede neue Nachricht mit Raumname; ein Tippen öffnet diesen Raum.
- **Datenschutz:** Link auf `https://realmquill.com/datenschutz` im Profil und in der Raumliste.
- **Verlassen:** löscht den Zugang auf dem Gerät. Mit dem Code kommt der Spieler wieder hinein, braucht dann
  aber einen anderen Namen, da Namen im Raum eindeutig sind.

## Voraussetzungen

- Android 8.0 (API 26) oder neuer.
- Android Studio mit AGP 9.2.1 und Gradle 9.4.1, dieselben Versionen wie die Studio-Vorlage.
- Das RealmQuill-Backend ist unter `https://realmquill.com` erreichbar (Server des Spielleiters, Cloudflare Tunnel).

## Server-Adresse

Die Adresse ist ein Build-Wert (`BuildConfig.SERVER_URL`), Standard `https://realmquill.com`. Für einen Test
gegen ein anderes Backend in `~/.gradle/gradle.properties` (nicht im Projekt, nicht im Git):

```properties
realmquill.serverUrl=http://192.168.1.11:8081
```

HTTP funktioniert nur im Debug-Build (`src/debug/res/xml/network_security_config.xml`). Der Release-Build
erlaubt nur HTTPS. Danach die Zeile wieder entfernen, sonst zeigt jeder weitere Build auf diesen Server.

## Testen im Heimnetz

1. **Backend starten:** wie gewohnt, Port 8081.
   - Das Backend muss im Netz erreichbar sein. Spring hört standardmässig auf allen Adressen.
2. **Firewall:** Die Windows-Firewall muss Port 8081 im privaten Netz erlauben, zum Beispiel in PowerShell
   als Administrator:
   `New-NetFirewallRule -DisplayName "RealmQuill 8081" -Direction Inbound -Protocol TCP -LocalPort 8081 -Profile Private -Action Allow`
3. **Raum öffnen:** in der Web-App unter **Chat** einen Raum öffnen. Die App zeigt den Code.
4. **IP-Adresse des PCs:** mit `ipconfig` ermitteln, Eintrag "IPv4-Adresse" des WLAN- oder LAN-Adapters,
   zum Beispiel `192.168.1.20`.
5. **App:** in Android Studio öffnen, Handy per USB oder WLAN-Debugging verbinden, **Run**.
6. **Server-Adresse:** `realmquill.serverUrl=http://192.168.1.20:8081` setzen (siehe oben), Debug-Build.
7. **In der App eingeben:** Code und Name.

Ohne Handy: `adb reverse tcp:8081 tcp:8081` leitet `localhost:8081` des Handys oder Emulators auf den PC
um. Dann `realmquill.serverUrl=http://localhost:8081`.

## Release signieren

Android installiert nur signierte Apps, und ein Update nur mit **demselben Schlüssel**. Geht der Keystore
verloren, müssen alle Spieler die App deinstallieren und neu installieren.

1. Keystore einmal anlegen, **ausserhalb** des Projekts und sicher aufbewahren (Backup):
   `keytool -genkeypair -v -keystore C:\Users\<Name>\keys\realmquill-chat.jks -alias realmquill -keyalg RSA -keysize 4096 -validity 10000`
2. `keystore.properties` im Projektordner anlegen (steht in `.gitignore`, nie committen):

   ```properties
   storeFile=C:/Users/<Name>/keys/realmquill-chat.jks
   storePassword=...
   keyAlias=realmquill
   keyPassword=...
   ```
3. `versionCode` in `app/build.gradle.kts` erhöhen, dann `gradlew assembleRelease`.
   Ergebnis: `app/build/outputs/apk/release/app-release.apk`.

Ohne `keystore.properties` bleibt der Release-Build unsigniert (`app-release-unsigned.apk`), der Debug-Build
funktioniert immer.

## Verteilung an die Spieler

Release-Build (signiert) auf den Server laden. Die Seite `https://realmquill.com/chat` zeigt den Link
**Android-App herunterladen**. Ablage auf dem Server: siehe `deploy/README.md` im Repository WorldQuill.
Für die Installation muss das Handy "Unbekannte Apps installieren" für den Browser erlauben.

## Sicherheit

- **Token:** Der Zugang zum Raum ist ein zufälliger Token. Das Backend speichert nur dessen SHA-256-Hash.
  - Die App speichert den Token nur im privaten Speicher der App.
  - Backup und Gerätewechsel sind ausgeschlossen (`allowBackup=false`, `data_extraction_rules.xml`).
- **HTTPS:** Der Release-Build erlaubt nur HTTPS (`src/main/res/xml/network_security_config.xml`). Nur der
  Debug-Build erlaubt HTTP für Tests im Heimnetz (`src/debug/res/xml/network_security_config.xml`).
- **Login:** Mit `AUTH_ENABLED=false` erreicht jedes Gerät im WLAN das ganze Backend, nicht nur den Chat. Für
  Spiele mit fremden Geräten im Netz den Login einschalten. Der Chat der Spieler braucht keinen Login.

## Aufbau (Clean Architecture)

| Schicht | Paket | Inhalt |
|---|---|---|
| Entity | `entity` | `ChatRoom`, `ChatParticipant`, `ChatMessage`, `ChatAccess` |
| Use Case | `usecase` | `ChatRoomSession` (ein Raum: Push, Wiederverbinden, verpasste Nachrichten), `ChatRoomSessions` (alle Räume), `ChatEntry` (Profil, Beitreten, Verlassen), `ChatThreads` (Chats im Raum), Regeln der Nachrichtenliste, Serveradresse; Ports `ChatApi` und `ChatAccessStore` |
| Adapter | `adapter` | `ChatViewModel` (Formular, Empfänger, Raum) |
| Framework | `framework` | `OkHttpChatApi` (REST und Server-Sent Events), `SharedPreferencesChatAccessStore`, `ChatConnectionService` (Vordergrunddienst), `ChatNotifications`, `ChatImageCache`, Compose-Oberfläche, `AppContainer` (Composition Root) |

Die Use Cases hängen nicht von Android ab. Die Tests laufen auf der JVM.

## Tests

`gradlew testDebugUnitTest` führt folgende Tests aus:

| Test | Prüft |
|---|---|
| `ChatRoomSessionTest` | Verlauf, Push, keine doppelten Nachrichten, Wiederverbinden mit verpassten Nachrichten, ungültiger Zugang, Senden |
| `ChatMessagesTest`, `ServerAddressTest`, `ChatEntryTest`, `ChatThreadsTest` | reine Regeln (Profil, Raumliste, Chats) |
| `ChatRoomSessionsTest` | eine Verbindung pro Raum, Schliessen entfernter Räume, Nachrichten mit Token |
| `OkHttpChatApiTest` | HTTP-Vertrag mit dem Backend gegen einen lokalen Testserver (MockWebServer): Pfade, Header, JSON, Fehler, Push |
| `LiveBackendTest` | gegen ein laufendes Test-Backend; ohne Umgebungsvariablen übersprungen |

Für `LiveBackendTest` braucht es diese Umgebungsvariablen:

- `CHAT_LIVE_SERVER=http://localhost:18081`
- `CHAT_LIVE_CODE=<Code eines Testraums>`

Nur gegen die Testdatenbank ausführen.
