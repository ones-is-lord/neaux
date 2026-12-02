# Neaux Model Library

## Goals
- Local-first GGUF library for on-device use.
- Easy model discovery/search/download from multiple sources.
- Clear runability guidance for the user's device.
- Keep BYOK/cloud model options.

## Sources (v1 adapters)
| Source | Search | Download | Cards/metadata |
|---|---|---|---|
| Hugging Face Hub | `GET /api/models?search=&filter=gguf&...` | file/sibling download | README/model card, config, tags, license, siblings |
| Ollama library | catalog/search adapter | pull/import where possible | model details, tags, sizes |
| LM Studio catalog | catalog adapter | download/import | model metadata |
| Direct URL | user-supplied | HTTP(S) download | inferred from GGUF + user input |
| Local import | SAF/file picker | copy/link into library | GGUF header/metadata |

## Unified Model Card
Merge:
- source metadata (author, license, likes/downloads, updated, tags, original card)
- GGUF metadata (arch, quant, context, tokenizer, chat template, vision/mmproj, MoE, split)
- Neaux local probe (load ok, tok/s, memory peak, tool-call JSON pass, recommended ctx)
- runability score (`Runs well`, `Tight`, `Maybe`, `Won't run`)

## Runability Estimator
Inputs: total RAM, available RAM, free storage, CPU/GPU/NPU, backend, model size, quant, context target, KV cache estimate, mmproj size.
Output: score + reasons + recommended settings.

## Storage
- Managed library: app private/external app storage.
- User-visible local copy: Downloads/Neaux Models or user-selected SAF directory.
- DB index: Room/SQLite metadata; SHA-256; provenance; probe results.

## Onboarding Recommendations
Recommend Wi-Fi. Show device tier and suggested starter models:
- Low RAM: small 1B-3B quantized GGUF
- Mid RAM: 4B-8B quantized
- High RAM/NPU: larger 8B+ or fast multimodal where supported

Users can skip and import later.

> **Gemini handoff note (2026-11-28):** This doc is design intent. For current implementation status and exact next steps, use `STATUS.md`, `TODO.md`, and `docs/neaux/GEMINI_FINISH_PLAN.md`. Do not treat scaffolded market/catalog items as complete.
