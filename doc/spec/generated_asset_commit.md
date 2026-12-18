# Asset generation commit boundary

The text provider proposes geometry; the art provider returns image bytes or a pending job.
The trusted game host downloads and verifies the completed image and assigns an immutable version ID.
Only then may it finish an art job with a serialized GeneratedAssetArtifact (version_id, asset_ref, pixel_width, pixel_height).

The executor's additive finish_asset_metadata operation:
- Requires its own active asset_metadata job with one already validated art dependency.
- Accepts exactly one asset version, matching the trusted manifest's ID, reference and image dimensions.
- Allows connection and covering edges only if at least one endpoint is that asset.
- Calls the headless AssetPlacementCatalog's atomic register_batch before marking metadata validated.
- Rejects malformed/mismatched geometry, leaving the catalog unchanged and preventing dependent jobs from starting.
- Publishes only the version ID as the downstream dependency, not image bytes or metadata JSON.
- Does not contact either API, download images, or reserve PixelLab credits. Provider dispatch remains separate.
- Existing finish interface is unchanged; the typed operation is for trusted asset-aware dispatchers, not direct submission by clients or AI.
- Runs on the single server writer, like the underlying catalog. A durable distributed queue will require transactions/idempotent retry across job and catalog state.

```mermaid
flowchart LR
  A[Completed art job] --> B[Trusted image manifest]
  C[AI geometry proposal] --> D[Typed metadata commit]
  B --> D
  D --> E{Catalog validation}
  E -->|valid| F[Immutable version ID]
  E -->|invalid| G[Reject dependent job]
```
