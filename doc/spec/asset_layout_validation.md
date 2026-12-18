# Asset layout validation (pre-map generation)

A generated location may propose an AssetLayout with width/height (1–128 tiles), up to 64 instances and 128 explicit connections.
Instances consist of a unique instance ID, an immutable catalog version and a ground-level pose.
The entire footprint must fit in the layout. Unknown versions, duplicate IDs, forbidden overlaps and unsupported elevations reject the whole layout.
Explicit connections address two distinct instance IDs and their ports; each instance port can be connected only once. The existing catalog determines valid directions and offsets. Unconnected ports are allowed, for example a fence end.
The server returns a pure solid-cell raster (1 solid, 0 otherwise) for a valid layout; invalid input returns an empty list. Visual-only crowns remain traversable unless another solid occupies the cell.
This is the deterministic validation boundary for AI location drafts, not the existing TileMap renderer or gameplay collision migration. It neither writes world state nor generates images. The legacy map code stays unchanged.
