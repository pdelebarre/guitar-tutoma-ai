#!/usr/bin/env python3
"""
Search service for guitar tutorial content, backed by ChromaDB.

The Java backend sends it the text chunks of each tutorial PDF to index, and
natural-language queries to answer.

Endpoints:
  POST /index    - (Re)index the text chunks of one tutorial
  POST /search   - Semantic search across all indexed tutorials
  GET  /health   - Health check

Run with:
    uvicorn chroma_service:app --host 0.0.0.0 --port 8001
Environment:
    CHROMA_PERSIST_DIR  where ChromaDB stores its data (default ./chroma_data)
"""

import os
from contextlib import asynccontextmanager
from typing import Annotated

import chromadb
from chromadb.config import Settings
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field, StringConstraints

COLLECTION_NAME = "guitar_tutorials"
METADATA_FIELDS = ("title", "difficulty", "genre", "techniques", "tuning", "musicalKey")

TutorialId = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,100}$")]


class IndexRequest(BaseModel):
    tutorialId: TutorialId
    chunks: list[Annotated[str, StringConstraints(max_length=20_000)]] = Field(min_length=1, max_length=5_000)
    metadata: dict[str, str] = Field(default_factory=dict)


class SearchRequest(BaseModel):
    query: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=500)]
    nResults: int = Field(default=10, ge=1, le=50)


def create_client(persist_dir: str):
    os.makedirs(persist_dir, exist_ok=True)
    return chromadb.PersistentClient(path=persist_dir, settings=Settings(anonymized_telemetry=False))


@asynccontextmanager
async def lifespan(application: FastAPI):
    if not hasattr(application.state, "client"):
        application.state.client = create_client(os.environ.get("CHROMA_PERSIST_DIR", "./chroma_data"))
    yield


app = FastAPI(title="Guitar tutorial search", lifespan=lifespan)


def collection():
    return app.state.client.get_or_create_collection(
        name=COLLECTION_NAME, metadata={"hnsw:space": "cosine"}
    )


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/index")
def index(request: IndexRequest):
    col = collection()
    # Replace whatever was indexed for this tutorial before
    col.delete(where={"tutorialId": request.tutorialId})

    meta = {key: str(request.metadata.get(key, "")) for key in METADATA_FIELDS}
    col.add(
        ids=[f"{request.tutorialId}_{i}" for i in range(len(request.chunks))],
        documents=request.chunks,
        metadatas=[{"tutorialId": request.tutorialId, "chunkIndex": i, **meta}
                   for i in range(len(request.chunks))],
    )
    return {"status": "ok", "tutorialId": request.tutorialId, "chunksIndexed": len(request.chunks)}


@app.post("/search")
def search(request: SearchRequest):
    col = collection()
    if col.count() == 0:
        return {"results": [], "query": request.query}
    try:
        found = col.query(
            query_texts=[request.query],
            n_results=min(request.nResults, col.count()),
            include=["documents", "metadatas", "distances"],
        )
    except Exception as exc:  # chromadb raises a variety of errors
        raise HTTPException(status_code=500, detail="Search failed") from exc

    results = []
    ids = (found.get("ids") or [[]])[0]
    for i, doc_id in enumerate(ids):
        meta = found["metadatas"][0][i] or {}
        distance = float(found["distances"][0][i])
        results.append({
            "id": doc_id,
            "tutorialId": meta.get("tutorialId", ""),
            "chunk": found["documents"][0][i],
            **{key: meta.get(key, "") for key in METADATA_FIELDS},
            # cosine distance -> similarity
            "relevanceScore": round(1.0 - distance, 4),
        })
    return {"results": results, "query": request.query}
