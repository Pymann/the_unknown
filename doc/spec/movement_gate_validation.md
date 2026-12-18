# Movement skill gates for generated routes

The generator may submit an explicit list of traversal gates on an existing TileMap.
Each gate is a coordinate, kind (swimming or climbing) and minimum positive skill rank. Swimming gates only open water (~); climbing gates only open rock (#). A gate cannot override an object, door, unknown terrain or out-of-bounds tile. Unmarked obstacles remain blocked even for trained characters.
The MovementProfile contains the authoritative skill ranks supplied by the server, never by the text model. The same deterministic reachability method can compare a novice and trained profile. A generator can prove a route is optional but skill-dependent by testing both profiles. Ordinary routes must still satisfy legacy MapValidator.
The route has explicit start and target coordinates, both must be enterable under the supplied profile. Use 4-neighbor traversal (same map convention as MapValidator). Door tiles do not act as intermediate paths.
Limits: 128x128 tiles, 256 gates; reject malformed map/gates, ambiguous duplicate cells and invalid coordinates. The method is pure: no provider calls, no world mutation.
This additive validation does not yet teach or train movement skills, persist gates in WorldFragment or enable player movement through them. Those runtime changes must use the same gate semantics upon integration.
