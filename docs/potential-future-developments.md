# Potential future developments

What this app could grow into, in the order we would build it.

**These are possibilities, not commitments.**

- **Ready** and **Missing** say what the code offers for an item today.
- **Proposal** marks a design suggestion of this page. **Open** marks a question
  that nobody has answered.
- Facts about other services were checked on 2026-12-28. What could not be
  confirmed in official documentation is called **unconfirmed**.

## The order at a glance

| # | Item | Needs first |
|---|------|-------------|
| 1 | [A crop editor](#1-a-crop-editor) | a design |
| 2 | [A fuller interface](#2-a-fuller-interface) | nothing |
| 3 | [Video](#3-video) | nothing; easier after 2 |
| 4 | [Paging for very large galleries](#4-paging-for-very-large-galleries) | nothing |
| 5 | [An offline archive on memory cards](#5-an-offline-archive-on-memory-cards) | 4 for big archives |
| 6 | [Storage that users own](#6-storage-that-users-own) | the groundwork of 5 |
| 7 | [Background sync with WorkManager](#7-background-sync-with-workmanager) | 6 |
| 8 | [Accounts on a small backend](#8-accounts-on-a-small-backend) | nothing |
| 9 | [Baseline Profiles and Macrobenchmark](#9-baseline-profiles-and-macrobenchmark) | a phone to measure on |
| 10 | [Two-phase start and prefetching](#10-two-phase-start-and-prefetching) | the numbers from 9 |
| 11 | [Settings with DataStore](#11-settings-with-datastore) | nothing |
| 12 | [Tablet layouts](#12-tablet-layouts) | nothing |
| 13 | [One module per feature](#13-one-module-per-feature) | more than two screens |
| 14 | [Glide in place of Coil](#14-glide-in-place-of-coil) | a reason |

**Why this order.** The crop editor comes first. It is small, and it is the first
feature that changes something. The interface follows, because it touches every screen and every
screenshot, and there will never be fewer of them. Video builds on the photo screen. Paging prepares the
grid for an archive that is larger than one phone. Memory cards and user-owned storage follow,
because both ask the same question:
how can several sources share one database, when some of them are away? Speed work comes
after there is something to measure, and structure work after there are enough screens to need it.

**Items 6 and 8 are two possible directions,** and which one to take, or both, is
[not decided](#two-possible-developments-not-decided). Their order here is no preference.

## 1. A crop editor

**Adds:** an edit button from Material 3 on the photo. It opens a simple screen where the user crops the photo,
with Save and Cancel.

**The interesting part is the draft.** Android may end the app at any moment to free memory, also in the middle of a
crop. The user should come back to the same photo with the same unfinished crop. So the draft can't live only in
memory. It goes into the database, in a store called `ContinuationStore`:

- **Create** a draft when an edit starts.
- **Read** it when the editor opens, also after a restart.
- **Update** it while the user crops.
- **Delete** it after Save or Cancel.

Save is meant to be a transaction: the crop is stored completely, or nothing has changed.

**Ready:** the back stack survives the end of the process, so it can bring the user back to the editor. Room is there,
with transactions and a test for migrations.
**Missing:** the button, the screen, the store, and the design.

**It isn't designed yet.** These questions are open:

- **What does Save keep?** The crop as a few numbers in the database, or a new image file? A file can't be part of a
  database transaction.
- **What does Back do?** It could keep the draft, delete it, or ask.
- **What happens to a draft that nobody returns to?** Removing the app from recents clears the back stack, and the database
  stays.
- **How do we keep links out?** A link from outside must not open an edit address.
- **Where do finished edits live?** They need a table of their own, because each gallery read replaces the table of
  photos.

The same store could later carry an answer from one screen to another, for example from a photo picker.

## 2. A fuller interface

**Adds:** an About page, a manual theme switch, and layouts for languages that read from right to left.

**Ready:** the Material 3 Expressive theme in light and dark, and a menu button whose menu holds the thumbnail
size. Every screen is drawn from one value and lambdas, so it can be dressed without touching its logic.
Paddings are the same on both sides, and the grid follows the reading direction by itself.
**Missing:** texts in resource files. All of them are in the code, so nothing can be translated. The app also never
tells Android that it supports the other direction, and the default is no.

### About

**About would be the first screen that isn't a photo,** and a good test of the design. It is one more route
without any data, one more operation in the navigator, and one registration in the app module. The
core learns that the place exists and nothing about how it looks. If it needed more
than that, the navigation design would be weaker than it claims.
The page itself holds the version, a sentence about the app and the licenses of its libraries.

### A manual theme switch

The app follows the phone. A switch (light, dark, system) is one more stored setting and one more entry in the menu.

### A second way to change the thumbnail size

Pinching the grid with two fingers. **Nothing may store a row or a column:** the number of columns can change while a
photo is open, or while the app isn't running. A place in the grid is a photo's id or its index.

### Right to left

Arabic, Hebrew and Persian readers start at the right edge.

| Part | What should happen |
|---|---|
| The grid | the newest photo is at the top right. Compose does this once the app declares its support |
| The button | sits at the end side, so it moves to the left |
| Swiping | the next photo comes from the left. Not tested yet |
| The back swipe | Android offers it from both edges, and a fade fits both |
| Photos | **never mirrored.** A mirrored photo is a wrong photo |
| Icons | arrows turn around, and a menu icon doesn't have to |
| Texts | come from resources, with whole sentences and no pieces glued together |

Numbers such as "400 × 300" inside a right-to-left sentence can come out in the wrong order and
need a look by someone who reads the language. Android has made-up test languages that
show most mistakes without a translation.

### Tests

Every screen in two themes and two directions would make far more pictures than anybody looks at. **Proposal:** each
picture has to be able to find a mistake that no other one finds. For right to left, that is the grid with photos and the
open menu. A plain test, without a picture, checks that every text comes from resources.

## 3. Video

**Adds:** videos in the grid, playback with Media3 ExoPlayer, and maybe later playback
in the background with controls on the lock screen.

**Ready:**
- Each page of the photo screen has a view model that ends with the page. That is the right
  moment to release a player.
- Every stored row already has its file type.

**Missing:**
- The gallery source asks only for images, and the app asks only for permission to see
  images. Since Android 13 video is a permission of its own.
- The file type stops at the database. Screens don't get it, and they need it to choose
  between a picture and a player.
- Thumbnails need a video decoder for the image loader.

**The rules that make it hard:** a player holds a hardware decoder, and a phone has few,
so each player needs one strict owner that releases it. A disk cache for video must exist
exactly once per process. Background playback is a service, a second way into the app
that lives without any screen.

**Who owns the player:** several pages of the photo screen are alive at once, and only the one in the
middle may play. **Proposal:** one player for the whole screen, handed to the page that settles.

## 4. Paging for very large galleries

**Adds:** loading tens of thousands of photos in pieces, with Paging 3.

**Ready:** the photos come from Room, which can hand out pages.

**Missing:** more than the grid. Reading the gallery builds the full list in memory, and
storing it writes the full list every time. Paging alone fixes only the last step.

**Why here:** nobody has seen a problem yet, and a first start with ten thousand photos on a
phone would tell. But an archive on memory cards (the next item) makes a huge grid normal.
The photo screen would have to load its neighbors from the same pages.

## 5. An offline archive on memory cards

**Adds:** a family's photos on memory cards, gigabytes on each, with no network. There may be
many cards, and only one is in the phone at a time. **The app remembers all of them:** every
photo stays in the grid with a small preview, and opening one says which card to insert.

**The simple way is wrong here:** read each card, and delete its rows when it disappears. For
cards that get swapped this is backwards. **A card that is out is not a card that is gone.**
Android gives the same advice: since Android 11 it lists cards that were seen recently, and
encourages apps to keep what they know about them.

**Ready:**
- Each stored photo knows the volume it came from (Android 10 and later).
- The gallery is read through Android's combined view of all attached storage, so photos on
  an inserted card should **already appear**. Not tried with a real card.
- The test for database migrations is there, waiting for a version 2.

**Missing:**
- **A snapshot per card.** Today a whole read replaces the whole table, so taking a card out
  looks the same as deleting its photos.
- **A state for "known, but not here".** Its row and preview exist, and its file doesn't.
- **Previews of our own.** Small copies in the app's storage, made while the card is in.
- **Identity, for cards and for photos.** See below.

### Who is this card, and which photo is this?

**The card.** Android gives a card a volume name and sometimes an id. Both can be missing or
change, for example after formatting. **Proposal:** the app writes a small file with an id of
its own onto the card, and the user gives the card a name, such as "Holidays 2010 to 2015".
That also works on another phone.

**The photo.** Today a photo's id is its number in the phone's gallery. That number belongs to
one phone, and Android warns apps to read everything again when its media database changes.
**Proposal:** an id made by the app, stored with the card's id and the path on the card. A
checksum recognizes a photo that was moved or copied. Links and the back stack carry
the app's id, so a restored screen can say "insert this card".

### Two ways to read a card

| | The phone's gallery index | A folder that the user picks (SAF) |
|---|---|---|
| Permission | the one the app already has | one grant for each card |
| Finding photos | Android has done it | the app walks the folders, which can be slow |
| Dates and sizes | already there | the app reads them from the files |
| Writing to the card | awkward for files of other apps | allowed in that folder |
| Our own small files | not meant for it | possible |

Since Android 11 the user can't pick the root of a card that the maker of the phone calls
reliable, but can pick a folder on it. So an archive would live in one folder per card. Whether
the grant still works after a card was out and comes back is **unconfirmed**, and it is
the first thing to try on a phone with a card slot.

### A card is not a backup

Cards get lost, and they fail without a warning. The app should say so and help:

- **Checksums** show that a photo has gone bad. They don't bring it back.
- **A second card does.** The app can tell which photos exist on only one card.
- **Copying is careful:** write under a new name, read it back, compare the checksum, and only then
  count it as archived. Nothing on the phone is deleted before that.
- **A card pulled out during a copy is normal.** Half a copy must never look like a photo.

### How it relates to storage that users own

**A card is storage that the user owns, without a network.** It has the same needs: a grant, a
listing, records beside the photos, and careful commits. It adds one of its own: being away for
months is normal, and not an error.

**Proposal:** treat a card as one more storage of the next item, with "may be absent" as a
capability. The archive would then be the first real use of the SAF step. The other
way is to keep cards inside the gallery reading: less work, reading only, and no archive.
**Open: which of the two.**

**Why it comes here:** its groundwork is a snapshot per source and ids of our own. Every later
source needs both.

## 6. Storage that users own

**Adds:** images, videos, audio and other media in storage that belongs to the user: a
folder, a home server, a cloud drive, a bucket. "Bring your own cloud", BYOC for short.

**The principle: the user owns the data, the storage account and the infrastructure.
The app neither requires nor operates a storage backend of its own.**

### Requirements

- Create, read, update and delete binary media: images, video, audio and more.
- Store and read JSON metadata that belongs to each object.
- List a directory or a prefix, and walk through everything below it where that applies.
- Keep the user's authorization and credentials across restarts.
- Read and write as streams. A large file never sits in memory as a whole.
- One storage interface that doesn't depend on any provider.
- Versions, checksums, and a way to notice conflicts.
- A design for several devices, and for synchronization later.

### Capabilities, not one big promise

There is one common interface, and a storage says what it can do. **The app asks before
it relies on something,** because providers differ in operations and in guarantees.

| Capability | What it covers |
|---|---|
| Blob CRUD | create, read, update and delete media as streams |
| Object listing | a directory or prefix, recursive where possible |
| JSON metadata | the record that belongs to a blob |
| Conditional writes, version checks | "write only if nobody changed it since I looked" |
| Change detection and synchronization | "what is new since last time?" |
| Sharing | optional |

The app's own model stays free of all this. Providers are adapters that can be swapped.

### Integration steps

| Step | Storage | How the app gets in |
|---|---|---|
| 1, the MVP | **Android Storage Access Framework (SAF)** | the user picks one root folder with `ACTION_OPEN_DOCUMENT_TREE`; the app keeps a persistent URI permission and walks the tree through `ContentResolver` and `DocumentsContract` |
| 2 | **WebDAV**: Nextcloud, ownCloud, Synology NAS and compatible servers | directly over the network |
| 3 | **Consumer clouds**: Google Drive, Dropbox, Microsoft OneDrive | OAuth 2.0, authorization code with PKCE |
| 4 | **S3-compatible stores**: AWS S3, Cloudflare R2, Backblaze B2, MinIO | access keys for the user's own bucket |
| 5 | **Other object stores**: Azure Blob Storage, Google Cloud Storage | when there is demand |

**A detail for step 3:** Google's own Android guide does not have an app write the PKCE
flow by hand. It points to a system client that asks the user and hands out short-lived
tokens, and it says not to keep refresh tokens on the device. So Google Drive may use
that client, while the others use the browser flow. Asking only for files that the app
creates or the user picks (`drive.file`) also avoids Google's review for broad access.

### Blobs and metadata must agree

A photo and its record are two objects, and no provider here promises to change both at
once. The app may stop between the two writes. **A half-finished update must never look
like a finished one.**

The design to investigate is **immutable objects and a commit manifest**:

1. Write the new blob under a new name. Never overwrite.
2. Write the new metadata, also under a new name.
3. Update a small manifest that names the active version, as one atomic step.
4. Readers follow the manifest, so they only see committed versions.
5. Where the provider supports it, make step 3 conditional (an ETag or a generation), so
   that two devices can't silently overwrite each other.

If the app stops before step 3, some unused objects are left behind and nothing is wrong.

**Proposal for storage without conditional writes, SAF included:** make the manifests
immutable, too. Each commit is a new small file that names its parent commit and carries
checksums. A torn file fails its checksum and is ignored. Two devices that change the same
photo leave two commits with the same parent. **The conflict is visible, not lost,**
and the app can keep both versions and ask.

**Open:**
- One manifest per photo, or one for the library? One per photo means fewer conflicts and
  more small files to list.
- When may unused objects be deleted? Another device might be in the middle of a commit.
- How is a deletion recorded, so that a device that was offline doesn't bring the photo back?

### What must not be promised

**No universal ACID, and no transactions across devices.** Each adapter documents its own
limits. A first look:

| Storage | What its documentation says | Not confirmed |
|---|---|---|
| SAF | flags on each document say what it allows. No checksum among its fields, and size and date may be unknown. Renaming can give a document a new id. On Android 11 and later the user can't pick the root of the storage or the Download folder. Access is lost if the folder is moved or deleted. Walking large folders can be slow | any atomic replace or conditional write. Assume none |
| WebDAV | the standard recommends ETags with `If-Match` against lost updates. A server may refuse a listing of unlimited depth | how each server behaves. Versioning is not part of this standard |
| Google Drive | changes the content of a file by its id | any support for `If-Match` on uploads |
| Dropbox | has an "update" write mode next to "add" and "overwrite", and a cursor to ask what changed | how a conflict is reported in detail |
| OneDrive | an upload session accepts `if-match` and answers 412 when the file has changed | whether this holds for every kind of account |
| AWS S3 | `If-Match` and `If-None-Match` on writes, with 412 or 409 on a conflict | |
| Cloudflare R2 | the same two headers on a single upload, checked atomically. The bucket versioning calls are not implemented | |
| Backblaze B2, MinIO | | conditional writes |
| Azure Blob Storage | conditional headers for blob operations | details not read |
| Google Cloud Storage | a generation number as the condition, 412 on a mismatch | |

"S3-compatible" describes the calls, not the guarantees. This is why capabilities are asked
for and not assumed.

### How it would sit in this app

Today everything flows one way: `MediaSource` reads the gallery, `MediaIndexer` writes rows,
screens read only the rows. **That stays.** A storage would be read into the same database,
and no screen would know where a photo lives.

**Proposal:**
- A pure module, `core/storage`, with the interface, the capabilities and the commit rules.
  The rules are plain Kotlin, so a fake storage that fails on demand can test every
  interrupted commit in milliseconds.
- One adapter per provider. SAF needs Android, so it lives in `app`.
- `MediaSource` stays the reading side, and a storage gets one that reads committed
  manifests. Writing is new, and it gets a door of its own.

**What has to change first.** The screens don't care where a photo comes from. The data layer still does, and memory
cards need the first two changes as well:

- **A second source would erase the first.** Every read replaces the whole table and
  deletes what it didn't bring. It has to replace only its own rows.
- **Ids are gallery numbers.** A file on a server has none. Rows need an id made by the app,
  plus the source and the object's name there. Links carry this id, too.
- **One indexer waits for one permission.** A folder that the user picked needs no gallery
  permission, but today both screens show nothing without it.
- **Rows have no version, checksum or size.**
- **The image loader opens Android's own addresses.** That covers SAF. A server needs a
  fetcher that knows the credentials, and the app has no internet permission yet.

### Where to start

**With SAF, tested against real document providers on a real phone,** not only a local folder.
A folder on a memory card is a good second case, because it can disappear at any moment.
It needs no account, no server and no network code, and it tests the hardest part: an
interface for a storage that promises little.

## 7. Background sync with WorkManager

**Adds:** work that finishes even if Android ends the app: uploads, downloads, retries.

**Ready:** the indexer is a plain class and doesn't depend on a screen.

**Missing:** today it runs in the process and ends with it. That is fine for reading a
gallery, which can start again, and wrong for a half-finished upload.

**Why after 6:** nothing needs it before there is something to send. The commit design makes
it simpler: a worker that is stopped halfway can start again and harm nothing.

## 8. Accounts on a small backend

**Adds:** the app's own user accounts, signed in with OAuth ("Sign in with Google" and its
relatives), on a lightweight Firebase backend. The backend holds the account and small
records, such as settings or a list of devices. It is also a good way to learn sign-in,
security rules, and what a server costs.

**Media isn't part of the backend.** Photos on our side would contradict section 6.

**Ready:** access to the gallery is already a live value behind an interface. Being signed
in can take the same shape, and the core never needs to see Firebase.
**Missing:** everything else: the accounts, the rules on the server, deleting an account,
and the internet permission.

For any network source: accept unknown fields, only ever add fields with defaults, and let the
network write the database.

### Two possible developments, not decided

Sections 6 and 8 are both possible, and **the choice is open.** Section 6 says that the app
neither requires nor operates a backend. Section 8 operates one, even if it is small.

| | User-owned storage | Accounts on a small backend |
|---|---|---|
| Who runs it | the user, or a provider the user chose | we do |
| Who pays | each user | we do, for everyone |
| What the user has to set up | a folder at best, a server or a bucket at worst | one tap to sign in |
| A new phone | connect the storage again | sign in, and the settings are back |
| Working on several devices | hard: many storages can't check for conflicts | easier: one database with one set of rules |
| If we stop | everything still works | accounts and records are gone |
| What we answer for | no user data | personal data, its safety and its deletion |
| What it teaches | storage, streams, commits, conflicts | OAuth, security rules, many users, server costs |

**What combining them would look like.** Media stays with the user, and the account
holds only small records: settings, a list of devices, and which kind of storage the user
connected, never its password or token. A new phone then asks for one sign-in and one grant
to the storage. Two ways to combine them:

- **Optional account:** everything works without it, and it only adds comfort. The rule of
  section 6 holds for anyone who doesn't sign in.
- **Required account:** simpler to build, because there is one case and not two. The rule of
  section 6 is then given up.

Signing in to the app and giving it access to a storage remain **two different grants**.
Someone can sign in with Google and keep the photos on a server at home.

## 9. Baseline Profiles and Macrobenchmark

**Adds:** a faster first start, and numbers that prove it.

**Ready:** one emulator test of the real app runs in CI. **Missing:** a benchmark module and a
real phone, because an emulator's times say little.

## 10. Two-phase start and prefetching

**Adds two things:**
- **A start in phases:** building objects stays cheap, and the warm-up work runs later, off
  the main thread, in the order critical, visible, idle.
- **Prefetching by distance:** the back stack tells how far a screen is from where the user
  is. Near ones get warmed up, and far ones keep only their route.

**Ready:** constructors only store references, and the back stack is a list that can be
measured. **Missing:** the numbers from 9. Without them this is speed work in the dark.

## 11. Settings with DataStore

**Adds:** more settings, such as the theme from section 2 and "sync only on Wi-Fi" from section 7.
**Ready:** the thumbnail size is stored this way, as a live value behind an interface.
Credentials are not settings and don't belong here in plain form.

## 12. Tablet layouts

**Adds:** the grid and the photo side by side on a wide screen.

**Ready:** the back stack is a list, and Navigation 3 can show its last two items together.
**Missing:** a layout, its screenshots, and a flight that works inside one screen.
The selected photo in the grid and the photo that a swipe ends on have to be the same one.

## 13. One module per feature

**Adds:** faster builds and clear ownership in a larger team.

**Ready:** routes are plain values, and screens are registered by one small function.
**Missing:** `Route` is a sealed type, and Kotlin wants all its subtypes in one module. It
would have to open up, and saving the back stack would have to learn about each module's
routes. With two screens this costs more than it gives.

## 14. Glide in place of Coil

**Adds:** closer integration with Google components that are built on Glide.

**Ready:** one loader is created in one place, and both photo requests are built in one file.
**Missing:** a reason. **Never both at once:** two loaders have two memory caches, and the photo
screen would no longer find the grid's thumbnail.

## Sources

Official pages behind the facts in sections 2, 5 and 6, read on 2026-12-28:

- [Android: right-to-left support](https://developer.android.com/guide/topics/manifest/application-element)
- [Android: documents and files](https://developer.android.com/training/data-storage/shared/documents-files), [shared media](https://developer.android.com/training/data-storage/shared/media), [MediaStore](https://developer.android.com/reference/android/provider/MediaStore), [document fields](https://developer.android.com/reference/android/provider/DocumentsContract.Document), [authorization](https://developer.android.com/identity/authorization)
- [WebDAV, RFC 4918](https://www.rfc-editor.org/rfc/rfc4918)
- [AWS S3 conditional writes](https://docs.aws.amazon.com/AmazonS3/latest/userguide/conditional-writes.html), [Cloudflare R2 S3 API](https://developers.cloudflare.com/r2/api/s3/api/), [Backblaze B2 S3 API](https://www.backblaze.com/docs/cloud-storage-call-the-s3-compatible-api)
- [Google Cloud Storage preconditions](https://docs.cloud.google.com/storage/docs/request-preconditions), [Azure conditional headers](https://learn.microsoft.com/en-us/rest/api/storageservices/specifying-conditional-headers-for-blob-service-operations)
- [Google Drive scopes](https://developers.google.com/workspace/drive/api/guides/api-specific-auth), [Dropbox migration guide](https://www.dropbox.com/developers/reference/migration-guide), [OneDrive upload sessions](https://learn.microsoft.com/en-us/graph/api/driveitem-createuploadsession?view=graph-rest-1.0)
