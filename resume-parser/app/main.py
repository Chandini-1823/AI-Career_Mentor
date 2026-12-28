import tempfile
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, UploadFile
from pypdf import PdfReader
from docx import Document

MAX_FILE_SIZE = 5 * 1024 * 1024
ALLOWED_TYPES = {
    "application/pdf": "pdf",
    "application/x-pdf": "pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document": "docx",
}
MIN_EXTRACTED_CHARS = 40

app = FastAPI(title="AI Career Mentor Resume Parser", version="1.1.0")


@app.get("/health")
def health():
    return {"status": "ok", "service": "resume-parser", "maxFileSizeMb": 5}


def resolve_kind(content_type: str | None, filename: str | None) -> str | None:
    normalized = (content_type or "").split(";")[0].strip().lower()
    if normalized in ALLOWED_TYPES:
        return ALLOWED_TYPES[normalized]
    if normalized in ("", "application/octet-stream"):
        ext = Path(filename or "").suffix.lower()
        if ext == ".pdf":
            return "pdf"
        if ext == ".docx":
            return "docx"
    return None


def validate_magic_bytes(kind: str, data: bytes) -> None:
    if kind == "pdf" and not data.lstrip().startswith(b"%PDF"):
        raise HTTPException(status_code=422, detail="Invalid PDF file header")
    if kind == "docx" and not data.startswith(b"PK"):
        raise HTTPException(status_code=422, detail="Invalid DOCX archive header")


def extract_pdf(path: Path) -> str:
    reader = PdfReader(str(path))
    pages = [(page.extract_text() or "").replace("\x00", "") for page in reader.pages]
    return "\n".join(line.strip() for line in pages if line.strip())


def extract_docx(path: Path) -> str:
    document = Document(str(path))
    parts = [p.text.strip() for p in document.paragraphs if p.text and p.text.strip()]
    for table in document.tables:
        for row in table.rows:
            cells = [cell.text.strip() for cell in row.cells if cell.text and cell.text.strip()]
            if cells:
                parts.append(" | ".join(cells))
    return "\n".join(parts).replace("\x00", "")


@app.post("/parse")
async def parse_resume(file: UploadFile = File(...)):
    kind = resolve_kind(file.content_type, file.filename)
    if not kind:
        raise HTTPException(status_code=415, detail="Only PDF and DOCX files are supported")

    data = await file.read(MAX_FILE_SIZE + 1)
    if not data:
        raise HTTPException(status_code=400, detail="The uploaded file is empty")
    if len(data) > MAX_FILE_SIZE:
        raise HTTPException(status_code=413, detail="File exceeds 5 MB limit")

    validate_magic_bytes(kind, data)

    suffix = ".pdf" if kind == "pdf" else ".docx"
    temp_path: Path | None = None
    try:
        with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as temp:
            temp.write(data)
            temp_path = Path(temp.name)
        text = extract_pdf(temp_path) if kind == "pdf" else extract_docx(temp_path)
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=422, detail=f"Unable to read {kind.upper()} file: {exc}") from exc
    finally:
        if temp_path is not None:
            temp_path.unlink(missing_ok=True)

    cleaned = text.strip()
    if len(cleaned) < MIN_EXTRACTED_CHARS:
        raise HTTPException(
            status_code=422,
            detail="Insufficient text extracted. Scanned/image PDFs are not supported because OCR is not implemented.",
        )

    return {
        "text": cleaned,
        "characters": len(cleaned),
        "format": kind,
        "filename": Path(file.filename or f"resume{suffix}").name,
    }
