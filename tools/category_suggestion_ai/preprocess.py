"""
Tiền xử lý text tiếng Việt cho TF-IDF + classifier (train & inference dùng chung).
Phù hợp báo cáo: giải thích từng bước trong README hoặc slide.
"""

import re
import unicodedata


def remove_extra_whitespace(text: str) -> str:
    return re.sub(r"\s+", " ", text.strip())


def strip_accents(text: str) -> str:
    """
    Bỏ dấu tiếng Việt (NFD + bỏ ký tự tổ hợp).
    Giúp mô hình nhỏ ổn định hơn khi dữ liệu có/không dấu lẫn lộn.
    Có thể TẮT nếu muốn giữ dấu (cần nhiều dữ liệu hơn).
    """
    nfd = unicodedata.normalize("NFD", text)
    return "".join(c for c in nfd if unicodedata.category(c) != "Mn")


def preprocess(text: str, *, remove_vietnamese_tones: bool = True) -> str:
    """
    Pipeline: lowercase → làm sạch → (tuỳ chọn) bỏ dấu.
    Số tiền: có thể gộp vào description phía client ("50000 đồng đi grab")
    hoặc bỏ — ở đây không tự thêm số từ field amount để tránh nhiễu khi train chỉ có text.
    """
    if not text:
        return ""
    s = text.lower().strip()
    s = remove_extra_whitespace(s)
    # Bỏ ký tự đặc biệt rất ít giá trị (giữ chữ, số, khoảng trắng)
    s = re.sub(r"[^\w\s\u00C0-\u024F]", " ", s, flags=re.UNICODE)
    s = remove_extra_whitespace(s)
    if remove_vietnamese_tones:
        s = strip_accents(s)
    return s.lower().strip()
