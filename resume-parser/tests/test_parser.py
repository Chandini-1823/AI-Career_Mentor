from fastapi.testclient import TestClient
from docx import Document
from app.main import app


client = TestClient(app)


def test_health():
    assert client.get("/health").json() == {"status": "ok"}


def test_docx_extraction(tmp_path):
    path = tmp_path / "resume.docx"
    document = Document()
    document.add_paragraph("Student Resume " * 8)
    document.save(path)
    with path.open("rb") as resume:
        response = client.post(
            "/parse",
            files={"file": ("resume.docx", resume, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")},
        )
    assert response.status_code == 200
    assert "Student Resume" in response.json()["text"]


def test_unsupported_file():
    response = client.post("/parse", files={"file": ("resume.txt", b"hello", "text/plain")})
    assert response.status_code == 415


def test_empty_document():
    response = client.post("/parse", files={"file": ("resume.docx", b"", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")})
    assert response.status_code == 400
