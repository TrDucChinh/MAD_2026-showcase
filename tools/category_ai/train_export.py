import json
import os
import re
import unicodedata
from dataclasses import dataclass

import pandas as pd
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import classification_report, accuracy_score
from sklearn.model_selection import train_test_split


def normalize_vi(text: str) -> str:
    """Lowercase + remove accent + remove junk + normalize spaces."""
    if not isinstance(text, str):
        return ""
    t = text.strip().lower()
    t = unicodedata.normalize("NFD", t)
    t = re.sub(r"[\u0300-\u036f]+", "", t)  # remove diacritics
    t = re.sub(r"[^a-z0-9]+", " ", t)
    t = re.sub(r"\s+", " ", t).strip()
    return t


def tokenize_unibi(text: str):
    t = normalize_vi(text)
    if not t:
        return []
    toks = t.split()
    out = list(toks)
    out += [f"{toks[i]}_{toks[i+1]}" for i in range(len(toks) - 1)]
    return out


@dataclass
class ExportedModel:
    classes: list
    vocab: dict
    idf: list
    coef: list
    intercept: list


def main():
    here = os.path.dirname(__file__)
    csv_path = os.path.join(here, "transactions_vi.csv")
    df = pd.read_csv(csv_path)
    df["text"] = df["text"].astype(str)
    df["label"] = df["label"].astype(str).str.strip().str.upper()

    X_train, X_test, y_train, y_test = train_test_split(
        df["text"].tolist(),
        df["label"].tolist(),
        test_size=0.25,
        random_state=42,
        stratify=df["label"].tolist(),
    )

    vectorizer = TfidfVectorizer(
        tokenizer=tokenize_unibi,
        preprocessor=None,
        token_pattern=None,
        lowercase=False,
        max_features=400,
        sublinear_tf=True,
    )
    Xtr = vectorizer.fit_transform(X_train)
    Xte = vectorizer.transform(X_test)

    clf = LogisticRegression(
        max_iter=2000,
        solver="liblinear",
        multi_class="ovr",
    )
    clf.fit(Xtr, y_train)

    pred = clf.predict(Xte)
    print("Accuracy:", accuracy_score(y_test, pred))
    print(classification_report(y_test, pred, digits=4))

    vocab = {k: int(v) for k, v in vectorizer.vocabulary_.items()}
    # sklearn stores idf_ aligned to feature indices
    idf = [float(x) for x in vectorizer.idf_.tolist()]
    classes = clf.classes_.tolist()
    # Round để JSON nhẹ hơn (đủ cho demo)
    coef = [[round(float(x), 6) for x in row] for row in clf.coef_.tolist()]  # [n_classes][n_features]
    intercept = [float(x) for x in clf.intercept_.tolist()]

    exported = ExportedModel(
        classes=classes,
        vocab=vocab,
        idf=idf,
        coef=coef,
        intercept=intercept,
    )

    out_dir = os.path.join(here, "out")
    os.makedirs(out_dir, exist_ok=True)
    out_path = os.path.join(out_dir, "category_model_v1.json")
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(exported.__dict__, f, ensure_ascii=False)
    print("Exported:", out_path)


if __name__ == "__main__":
    main()

