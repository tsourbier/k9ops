# K9Ops

**Version:** 0.1 | **Status:** Unreleased draft.

The operational language for describing infrastructure and its observed state. The fuller
domain model is in [DOMAIN-MODEL.md](docs/DOMAIN-MODEL.md).

## Language

**Herd membership**:
An association by which a Herd includes a Resource or another Herd in its operational scope,
including across operator-managed infrastructure, cloud services and third-party systems.
_Avoid_: Assuming membership implies ownership or management authority.

**Certificate slot**:
A stable certificate use whose issued certificate may change through renewal.
_Avoid_: Treating the issued certificate or its public key as the slot's identity.

**Monitoring location**:
The place and network perspective from which a check is performed.
_Avoid_: Environment, checked subject.

**Backup recoverability**:
Evidence that protected data can be restored successfully.
_Avoid_: Inferring recoverability from storage persistence or backup execution alone.
