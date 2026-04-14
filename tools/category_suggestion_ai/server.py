"""
API inference nhỏ (FastAPI) cho app mobile.
Chạy sau khi train:  uvicorn server:app --reload --host 0.0.0.0 --port 8000

POST /predict-category
"""

from pathlib import Path
from typing import List

import joblib
import numpy as np
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

from preprocess import preprocess

ROOT = Path(__file__).resolve().parent
MODEL_PATH = ROOT / "models" / "category_pipeline.pkl"

app = FastAPI(title="Category Suggestion API", version="1.0.0")

# Cho phép app Android emulator / thiết bị thật gọi (điều chỉnh origin khi deploy)
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

_pipeline = None


def get_pipeline():
    global _pipeline
    if _pipeline is None:
        if not MODEL_PATH.is_file():
            raise RuntimeError(
                f"Chưa có file model tại {MODEL_PATH}. Chạy: python train_model.py"
            )
        _pipeline = joblib.load(MODEL_PATH)
    return _pipeline


class PredictRequest(BaseModel):
    description: str = Field(..., min_length=1, description="Mô tả giao dịch (tiếng Việt)")
    amount: float | None = Field(None, description="Số tiền (optional — có thể mở rộng ghép vào text)")
    transactionType: str = Field("expense", description="income | expense")


class PredictResponse(BaseModel):
    suggestedCategory: str
    confidence: float
    alternatives: List[str]


@app.on_event("startup")
def load_model_on_startup():
    try:
        get_pipeline()
    except RuntimeError as e:
        print(f"WARNING: {e}")


@app.get("/health")
def health():
    return {"status": "ok", "model_loaded": _pipeline is not None}


@app.post("/predict-category", response_model=PredictResponse)
def predict_category(body: PredictRequest):
    """
    Trả về nhãn category (Food, Transport, ...) + độ tin cậy + 2 gợi ý thay thế.
    """
    raw = body.description.strip()
    if not raw:
        raise HTTPException(status_code=400, detail="description không được rỗng")

    text_clean = preprocess(raw)

    try:
        pipe = get_pipeline()
    except RuntimeError as e:
        raise HTTPException(status_code=503, detail=str(e)) from e

    try:
        proba = pipe.predict_proba([text_clean])[0]
        classes = pipe.classes_
        pred_idx = int(np.argmax(proba))
        suggested = str(classes[pred_idx])
        confidence = float(proba[pred_idx])

        order = np.argsort(-proba)
        alts: List[str] = []
        for idx in order:
            lab = str(classes[idx])
            if lab == suggested:
                continue
            alts.append(lab)
            if len(alts) >= 2:
                break
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Lỗi inference: {e!s}") from e

    return PredictResponse(
        suggestedCategory=suggested,
        confidence=round(confidence, 4),
        alternatives=alts,
    )
