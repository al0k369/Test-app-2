# RunTrack Firestore Security Specification

## 1. Data Invariants
1. **Default Deny**: All unmatched paths are strictly denied (`allow read, write: if false`).
2. **User Isolation**: Every `/users/{userId}` document and `/users/{userId}/runs/{runId}` subcollection document can only be read, queried, created, updated, or deleted by the authenticated owner where `request.auth.uid == userId` and `resource.data.userId == request.auth.uid`.
3. **Immutable Ownership & Timestamps**: `userId`, `dateString`, `startTimeEpochMs`, and `createdAt` cannot be mutated after creation.
4. **Strict Key & Bounds Validation**: Every write validates field types, string/list size bounds, numeric ranges, and server timestamp upper bounds (`<= request.time`).

## 2. The "Dirty Dozen" Payloads
1. **Unauthenticated Read/Write**: `auth = null` attempting `get` or `create` on `/users/alice/runs/run_1`.
2. **Cross-User Read**: Authenticated `bob_456` attempting `get` or `list` on `/users/alice_123/runs`.
3. **Identity Spoofing on Create**: `alice_123` writing to `/users/alice_123/runs/run_1` with `userId: "bob_456"`.
4. **Shadow/Ghost Field Injection**: Adding `"isAdmin": true` or `"unverifiedField": "hack"` to a run payload.
5. **Unfiltered List Query**: Querying `/users/alice_123/runs` without `.where("userId", "==", "alice_123")`.
6. **Future Timestamp Spoofing**: Submitting `createdAt` in the future (`> request.time`).
7. **Invalid Date Format**: Submitting `dateString: "11-02-2026"` instead of `YYYY-MM-DD`.
8. **Negative Telemetry Metrics**: Submitting `distanceMeters: -50.0` or `durationSeconds: -10`.
9. **Oversized Route Array**: Submitting `routePoints` exceeding 5,000 points or non-list type.
10. **Immutable Field Mutation**: Updating `createdAt`, `userId`, or `dateString` on an existing run.
11. **Path ID Poisoning**: Creating a document with an invalid or >128 char document ID.
12. **Value Poisoning on Update**: Updating `notes` with a non-string or >500 character string.
