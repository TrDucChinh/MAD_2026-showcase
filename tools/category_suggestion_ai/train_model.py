"""
Train TF-IDF + Logistic Regression cho phân loại mô tả giao dịch → category.
Chạy:  python train_model.py
Output: models/category_pipeline.pkl
"""

from pathlib import Path

import joblib
import pandas as pd
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    classification_report,
    f1_score,
    precision_score,
    recall_score,
)
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.feature_extraction.text import TfidfVectorizer

from preprocess import preprocess

# Đường dẫn gốc = thư mục chứa script này
ROOT = Path(__file__).resolve().parent
DATA_PATH = ROOT / "data" / "training_data.csv"
MODEL_DIR = ROOT / "models"
MODEL_PATH = MODEL_DIR / "category_pipeline.pkl"


def main() -> None:
    MODEL_DIR.mkdir(parents=True, exist_ok=True)

    df = pd.read_csv(DATA_PATH)
    if "text" not in df.columns or "category" not in df.columns:
        raise ValueError("CSV cần cột: text, category")

    # Tiền xử lý (thống nhất với API inference)
    df["text_clean"] = df["text"].astype(str).map(lambda t: preprocess(t))

    X = df["text_clean"]
    y = df["category"]

    X_train, X_test, y_train, y_test = train_test_split(
        X,
        y,
        test_size=0.2,
        random_state=42,
        stratify=y,
    )

    # Pipeline: TF-IDF (unigram + bigram nhẹ) → Logistic Regression đa lớp
    pipeline = Pipeline(
        [
            (
                "tfidf",
                TfidfVectorizer(
                    ngram_range=(1, 2),
                    min_df=1,
                    max_df=0.95,
                    sublinear_tf=True,
                ),
            ),
            (
                "clf",
                LogisticRegression(
                    max_iter=2000,
                    solver="lbfgs",
                    random_state=42,
                ),
            ),
        ]
    )

    pipeline.fit(X_train, y_train)
    y_pred = pipeline.predict(X_test)

    acc = accuracy_score(y_test, y_pred)
    p_macro = precision_score(y_test, y_pred, average="macro", zero_division=0)
    r_macro = recall_score(y_test, y_pred, average="macro", zero_division=0)
    f1_macro = f1_score(y_test, y_pred, average="macro", zero_division=0)

    print("=== Test metrics ===")
    print(f"Accuracy : {acc:.4f}")
    print(f"Precision (macro): {p_macro:.4f}")
    print(f"Recall (macro)   : {r_macro:.4f}")
    print(f"F1 (macro)       : {f1_macro:.4f}")
    print("\n=== Classification report ===")
    print(classification_report(y_test, y_pred, zero_division=0))

    joblib.dump(pipeline, MODEL_PATH)
    print(f"\nSaved model -> {MODEL_PATH}")


if __name__ == "__main__":
    main()
