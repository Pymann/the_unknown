# Asset placement metadata and generation registration

The AIML Asset Engine remains responsible for loading/rendering, leases and cache.
The server stores geometry and compatibility metadata only. Both catalogues use
the same immutable asset version ID. No GPU handle is persisted or placed in a
model prompt. A generated image is not eligible for location assembly until the
worker registers its metadata and validates compatibility.

~~~mermaid
flowchart LR
  A[Existing asset or newly generated image] --> M[Placement metadata]
  M --> V[Deterministic validator]
  V --> D[(Asset placement catalogue)]
  D --> R[Location placement rules]
  D --> C[Client managed asset catalog]
  C --> E[AIML Asset Engine]
~~~

## Coordinates and geometry

Use tile footprint width/height (1–32) independent from pixel dimensions.
A version has one or more masks, each with a unique signed draw_z offset
(-8..8), exactly footprint height rows of footprint width ASCII characters:
"." transparent, "S" physically occupied, "V" visual-only (occlusion).
The mask is relative to an asset's anchor (x,y). Depth sort by draw_z, then
anchor y, then anchor x. No two solids may occupy the same XY tile, regardless
of draw_z. Visual overlap is allowed only if the upper version has an explicit
directed cover relation to the lower version; same-version cover is explicit.
Coincident visual layers with identical anchors are rejected as ambiguous.
This distinguishes a tree canopy occluding a grave behind it from the grave
being placed on top of the tree or into its root. Draw order is not physical
support. In this initial ground-level placement slice elevation must be zero;
elevated supports/platforms are a separate future feature, not inferred from
draw_z.

## Join compatibility

Ports have a stable ID, boundary cell and outward cardinal direction.
Connection edges reference two existing version+port pairs and are symmetric
relations. Require opposite directions and adjacent cells in world coordinates
when connecting; compatibility is explicit, never inferred from a similar
image name. A corner piece can connect east and north to different versions.
Cross-version compatibility can be added later without mutating an existing
asset definition. Location assembly asks placement overlap and intentionally
connected seams separately; unrelated adjacent scenery requires no connector.

## Registration / storage

Register one or more versions and their cover/join relations as one local
catalogue snapshot. Existing version definitions are immutable; exact replay
is idempotent and changed payload for the same ID conflicts. Relations must
reference known versions and valid ports, including new versions in the same
batch. All validation happens before writing. The initial local single-writer
memory/device backend uses bounded snapshot storage, max 256 versions,
1024 joins and 1024 covers, with readback verification. No change to existing
asset APIs nor automatic deletion. Later use transaction/indexed storage for
the MMO catalog. File/content checks and provider provenance remain in the
asset-generation worker; do not expose this registration method directly to
clients or raw AI output.

Tests: tree/trees, gravestone behind canopy versus root or unsupported
elevation, exact fence connections, invalid ports and unknown references,
batch rollback, duplicate replay, lookup by kind/style/tags, reopened catalogue.
The actual map solver and PixelLab registration dispatch are follow-up steps;
this is the server-side contract and deterministic placement service.
