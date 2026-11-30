"""
Tests for chroma_service.py with an in-memory stand-in for ChromaDB, so they run
without the (large) chromadb package:  pip install fastapi httpx pytest && pytest
"""
import sys
import types
import unittest

# ---- minimal fake of the chromadb API used by the service ----------------------------


class FakeCollection:
    def __init__(self):
        self.docs = {}

    def delete(self, where):
        key, value = next(iter(where.items()))
        self.docs = {i: d for i, d in self.docs.items() if d[1].get(key) != value}

    def add(self, ids, documents, metadatas):
        for i, doc, meta in zip(ids, documents, metadatas):
            self.docs[i] = (doc, meta)

    def count(self):
        return len(self.docs)

    def query(self, query_texts, n_results, include):
        words = set(query_texts[0].lower().split())
        scored = sorted(
            self.docs.items(),
            key=lambda item: -len(words & set(item[1][0].lower().split())),
        )[:n_results]
        return {
            "ids": [[i for i, _ in scored]],
            "documents": [[d for _, (d, _) in scored]],
            "metadatas": [[m for _, (_, m) in scored]],
            "distances": [[1.0 - len(words & set(d.lower().split())) / max(len(words), 1)
                           for _, (d, _) in scored]],
        }


class FakeClient:
    def __init__(self):
        self.col = FakeCollection()

    def get_or_create_collection(self, name, metadata):
        return self.col


fake_chromadb = types.ModuleType("chromadb")
fake_chromadb.PersistentClient = lambda path, settings: FakeClient()
fake_config = types.ModuleType("chromadb.config")
fake_config.Settings = lambda **kwargs: None
sys.modules.setdefault("chromadb", fake_chromadb)
sys.modules.setdefault("chromadb.config", fake_config)

from fastapi.testclient import TestClient  # noqa: E402

import chroma_service  # noqa: E402


class ChromaServiceTest(unittest.TestCase):

    def setUp(self):
        chroma_service.app.state.client = FakeClient()
        self.client = TestClient(chroma_service.app)

    def test_health(self):
        self.assertEqual(self.client.get("/health").json(), {"status": "ok"})

    def test_search_on_empty_index_returns_nothing(self):
        response = self.client.post("/search", json={"query": "blues"})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["results"], [])

    def test_index_then_search(self):
        self.client.post("/index", json={
            "tutorialId": "blues-1",
            "chunks": ["slow blues in E with bends", "turnaround lick"],
            "metadata": {"title": "Blues", "genre": "Blues"},
        })
        self.client.post("/index", json={"tutorialId": "folk-1", "chunks": ["fingerpicking folk pattern"]})

        results = self.client.post("/search", json={"query": "blues bends", "nResults": 2}).json()["results"]
        self.assertEqual(results[0]["tutorialId"], "blues-1")
        self.assertEqual(results[0]["title"], "Blues")
        self.assertGreater(results[0]["relevanceScore"], results[1]["relevanceScore"])

    def test_reindex_replaces_previous_chunks(self):
        for chunks in (["a", "b", "c"], ["only one"]):
            r = self.client.post("/index", json={"tutorialId": "t", "chunks": chunks})
            self.assertEqual(r.status_code, 200)
        self.assertEqual(chroma_service.app.state.client.col.count(), 1)

    def test_validation(self):
        self.assertEqual(self.client.post("/index", json={"tutorialId": "../x", "chunks": ["a"]}).status_code, 422)
        self.assertEqual(self.client.post("/index", json={"tutorialId": "t", "chunks": []}).status_code, 422)
        self.assertEqual(self.client.post("/search", json={"query": "   "}).status_code, 422)
        self.assertEqual(self.client.post("/search", json={"query": "x", "nResults": 500}).status_code, 422)


if __name__ == "__main__":
    unittest.main()
