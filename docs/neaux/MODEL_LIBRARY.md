# Neaux Model Library

The model library imports local GGUF files and tells the user how well the device can run them. It does not download
models or run inference itself; inference stays with the existing Buddy/Linux agent stack.

## Import

`NeauxModelsActivity` opens Android's document picker. `ModelCatalog.importUri()`:

1. Accepts only a `.gguf` file.
2. Streams it to `files/neaux/models/.import.part`, rejecting files over 16 GB or when free storage would drop below
   a 256 MB reserve.
3. Computes SHA-256 while copying.
4. Parses the GGUF header and metadata with `GgufMetadata`.
5. Renames the file to a unique slug under `files/neaux/models/`.
6. Stores a `ModelRecord` in `files/neaux/models/index.json`.

The record keeps the display name, file name, path, byte size, SHA-256, import time, source, raw metadata JSON,
split label, runability verdict, reason and recommended context.

## GGUF parsing

`GgufMetadata.read(File)` reads the GGUF magic, version, tensor and metadata counts, and the metadata key/value table.
It extracts the common keys used by the UI, including architecture, name, quantization/file type, context length,
license and split information. A bad magic or truncated header produces an error instead of a partial record.

## Runability estimate

`Runability.estimate()` uses:

- total and available RAM from `ActivityManager.MemoryInfo`
- free app storage from `StatFs`
- model size
- context length from metadata
- a KV-cache allowance of at least 256 MB or 1/8 of the model size

Verdicts:

| Verdict | Meaning |
|---|---|
| `Runs well` | Available RAM is at least 1.5x the estimate and storage has headroom |
| `Tight` | Available RAM meets the estimate; close other apps first |
| `Maybe` | Total RAM meets the estimate but available RAM does not; a smaller context may work |
| `Won't run` | Not enough RAM or storage |

The recommended context is capped at the model's context length and 8192, and lowered to 4096 or 2048 on
low-memory devices. This is a heuristic, not a benchmark. Re-check after memory conditions change.

## Storage

| Path | Contents |
|---|---|
| `files/neaux/models/index.json` | Model records |
| `files/neaux/models/<id>.gguf` | Imported model file |
| `files/neaux/models/.import.part` | Temporary copy during import |

Deleting a model removes its index entry and its GGUF file.

## Not implemented

- Model search or download from Hugging Face, Ollama, LM Studio or a direct URL.
- Download progress, cancel, resume or checksum verification against a remote source.
- Grouping split GGUF files (`-00001-of-000NNNNN`) into one model; the split label is recorded but files are separate.
- Running a model from this screen. The existing agent runtime handles execution.
- Benchmarking tokens per second or tool-call accuracy.
