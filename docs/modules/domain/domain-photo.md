# domain-photo — Binary Store + Metadata (Leaf)

**Gradle:** `:domain:domain-photo` · **Package root:** `dev.thural.quietspace.domain.photo`
**Dependencies:** `implementation(core-shared, core-data)`, `thumbnailator`,
`spring-boot-starter-actuator`; `testImplementation(core-web)`. Zero domain
dependencies — leaf module; user linkage via shared-kernel `UserProfilePort`.

## 1. Responsibilities / Features

Generic attachment store for posts/messages/avatars:

- `uploadPhoto` / `uploadProfilePhoto` / `persistPhotoEntity`, byte downloads
  (`getByName/Entity/Id`, `getData`), `deleteByEntity/Id`.
- Thumbnail resize (via `core-shared ImageCompressionUtil` + Thumbnailator).
- Profile-photo sync without depending on user domain: calls
  `core-shared.UserProfilePort.setProfilePhoto` (implemented by `domain-user`).
- Metadata-only summaries (no bytes) for cross-domain display.

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `api/PhotoQueryPort` (`getPhotoSummary`, `getPhotoSummaryByEntityId`, batch `getPhotosSummary`) + `api/PhotoQueryAdapter` + `api/dto/PhotoSummaryDTO(id,name,type,userId,entityId,entityType)` | Public inbound read port | Metadata reads (no bytes) by post/message/user flows |
| `PhotoService` (`uploadProfilePhoto/uploadPhoto/persistPhotoEntity/getByName/Entity/Id/getData/deleteByEntity/Id`) | Service contract | Called by `domain-post`/`domain-message` for persist/delete + by controllers for downloads |
| `controller/PhotoController` (`/api/v1/photos`: upload, upload/profile, get by name/post, delete profile/byId) + `dto/PhotoResponse(BaseResponse)` | REST photos | Clients |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Photo` (`@Lob byte[] data` + `name/type/userId/entityId/entityType`), `PhotoRepository` (`findByEntityId` + CRUD) | Aggregate + persistence |
| `PhotoServiceImpl` | Storage logic, thumbnail resize, `UserProfilePort` sync, mapper logic inline |
| `health/PhotoHealthIndicator` | Actuator health |
