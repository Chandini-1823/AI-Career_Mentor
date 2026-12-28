import tempfile
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, UploadFile
from pypdf import PdfReader
from docx import Document

MAX_FILE_SIZE = 5 * 1024 * 1024
ALLOWED_TYPES = {
    "application/pdf": "pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document": "docx",
}

app = FastAPI(title="AI Career Mentor Resume Parser")


@app.get("/health")
def health():
    return {"status": "ok"}


def extract_pdf(path: Path) -> str:
    reader = PdfReader(str(path))
    return "\n".join(page.extract_text() or "" for page in reader.pages)


def extract_docx(path: Path) -> str:
    document = Document(str(path))
    paragraphs = [p.text for p in document.paragraphs if p.text.strip()]
    for table in document.tables:
        for row in table.rows:
            paragraphs.append(" ".join(cell.text for cell in row.cells))
    return "\n".join(paragraphs)


@app.post("/parse")
async def parse_resume(file: UploadFile = File(...)):
    content_type = file.content_type or ""
    kind = ALLOWED_TYPES.get(content_type)
    if not kind:
        raise HTTPException(status_code=415, detail="Only PDF and DOCX files are supported")

    data = await file.read()
    if not data:
        raise HTTPException(status_code=400, detail="The uploaded file is empty")
    if len(data) > MAX_FILE_SIZE:
        raise HTTPException(status_code=413, detail="File exceeds 5 MB limit")

    suffix = ".pdf" if kind == "pdf" else ".docx"
    try:
        with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as temp:
            temp.write(data)
            temp_path = Path(temp.name)
        text = extract_pdf(temp_path) if kind == "pdf" else extract_docx(temp_path)
    except Exception as exc:
        raise HTTPException(status_code=422, detail=f"Unable to read {kind.upper()} file: {exc}") from exc
    finally:
        if "temp_path" in locals():
            temp_path.unlink(missing_ok=True)

    if len(text.strip()) < 40:
        raise HTTPException(
            status_code=422,
            detail="Insufficient text extracted. Scanned/image PDFs are not supported because OCR is not implemented.",
        )
    return {"text": text.strip(), "characters": len(text.strip()), "format": kind}
