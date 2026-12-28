from io import BytesIO
from fastapi.testclient import TestClient
from docx import Document
from pypdf import PdfWriter
from app.main import MAX_FILE_SIZE, app


client = TestClient(app)


def build_pdf_bytes(text_lines: list[str]) -> bytes:
    """Create a valid minimal single-page PDF containing selectable text."""
    stream_lines = ["BT", "/F1 12 Tf", "50 750 Td"]
    for idx, line in enumerate(text_lines):
        escaped = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        if idx > 0:
            stream_lines.append("0 -18 Td")
        stream_lines.append(f"({escaped}) Tj")
    stream_lines.append("ET")
    stream_data = "\n".join(stream_lines).encode("latin-1")

    objects = [
        b"1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
        b"2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
        b"3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
        f"4 0 obj\n<< /Length {len(stream_data)} >>\nstream\n".encode("latin-1") + stream_data + b"\nendstream\nendobj\n",
        b"5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
    ]

    buf = BytesIO()
    buf.write(b"%PDF-1.4\n")
    offsets = [0]
    for obj in objects:
        offsets.append(buf.tell())
        buf.write(obj)
    xref_pos = buf.tell()
    buf.write(f"xref\n0 {len(objects) + 1}\n".encode("latin-1"))
    buf.write(b"0000000000 65535 f \n")
    for offset in offsets[1:]:
        buf.write(f"{offset:010d} 00000 n \n".encode("latin-1"))
    buf.write(
        f"trailer\n<< /Size {len(objects) + 1} /Root 1 0 R >>\nstartxref\n{xref_pos}\n%%EOF\n".encode("latin-1")
    )
    return buf.getvalue()


def test_health():
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "ok"


def test_pdf_extraction():
    pdf_bytes = build_pdf_bytes([
        "Jane Doe - Computer Science Undergraduate",
        "Skills: Python, FastAPI, Java, Spring Boot, MySQL, React, Git",
        "Project: AI Career Mentor Resume Analysis Platform",
    ])
    response = client.post(
        "/parse",
        files={"file": ("jane_resume.pdf", pdf_bytes, "application/pdf")},
    )
    assert response.status_code == 200
    payload = response.json()
    assert payload["format"] == "pdf"
    assert "Jane Doe" in payload["text"]
    assert "Spring Boot" in payload["text"]
    assert payload["characters"] >= 40


def test_docx_extraction_paragraphs_and_tables(tmp_path):
    path = tmp_path / "resume.docx"
    document = Document()
    document.add_paragraph("Student Resume - B.Tech Computer Science")
    table = document.add_table(rows=1, cols=2)
    table.rows[0].cells[0].text = "Technical Skills"
    table.rows[0].cells[1].text = "Java, Spring Boot, React, SQL, Docker"
    document.save(path)
    with path.open("rb") as resume:
        response = client.post(
            "/parse",
            files={
                "file": (
                    "resume.docx",
                    resume,
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                )
            },
        )
    assert response.status_code == 200
    payload = response.json()
    assert payload["format"] == "docx"
    assert "Student Resume" in payload["text"]
    assert "Docker" in payload["text"]


def test_octet_stream_pdf_supported_by_extension():
    pdf_bytes = build_pdf_bytes([
        "Alex Student Resume",
        "Education: B.Tech Information Technology 2026",
        "Skills: Python, SQL, Machine Learning, Pandas, Scikit-Learn",
    ])
    response = client.post(
        "/parse",
        files={"file": ("alex.pdf", pdf_bytes, "application/octet-stream")},
    )
    assert response.status_code == 200
    assert response.json()["format"] == "pdf"


def test_unsupported_file():
    response = client.post("/parse", files={"file": ("resume.txt", b"hello", "text/plain")})
    assert response.status_code == 415


def test_empty_document():
    response = client.post(
        "/parse",
        files={
            "file": (
                "resume.docx",
                b"",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            )
        },
    )
    assert response.status_code == 400


def test_corrupted_pdf_rejected():
    response = client.post(
        "/parse",
        files={"file": ("fake.pdf", b"not actually a pdf file", "application/pdf")},
    )
    assert response.status_code == 422


def test_scanned_or_blank_pdf_returns_ocr_limitation():
    writer = PdfWriter()
    writer.add_blank_page(width=612, height=792)
    buf = BytesIO()
    writer.write(buf)
    response = client.post(
        "/parse",
        files={"file": ("blank.pdf", buf.getvalue(), "application/pdf")},
    )
    assert response.status_code == 422
    assert "OCR" in response.json()["detail"]


def test_file_size_limit():
    oversized = b"%PDF-" + (b"0" * (MAX_FILE_SIZE + 10))
    response = client.post(
        "/parse",
        files={"file": ("big.pdf", oversized, "application/pdf")},
    )
    assert response.status_code == 413
