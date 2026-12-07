# MEDAD — project information

- Package: `com.medad.reader`
- Architecture: MVVM. `data/` (Room, DataStore, repositories), `domain/` (format detection, text decoding, sorting), `reader/` (PDF session, reader view model and screens), `ui/` (app view model, library, lists, settings, theme).
- Manual dependency wiring through `MedadApplication` (Hilt is not needed at this size).
- Database: Room v2 (`documents`, `bookmarks`, `notes`, `highlights`, `page_text`); MIGRATION_1_2 is explicit. Annotations carry no foreign keys; cleanup on library removal is done in `DocumentRepository.remove`.
- Search: `domain/SearchText` folds Arabic text with an offset map; PDF text comes from `PdfTextIndexer` (PdfBox-Android) cached in `page_text`.
- Auto-scroll: pure math in `domain/AutoScroll`, driven by a frame loop in `ReaderScreen`.
- Backup: versioned JSON (`backup/`), merge-style restore in one Room transaction.
- PDF: `android.graphics.pdf.PdfRenderer`, serialized by a mutex, bitmap cache capped at 1/6 of the heap (max 96 MB), width capped at 2200 px.
- TXT: whole file read (max 25 MB), split into paragraphs, rendered lazily.

## Roadmap
2. (done) In-document search, bookmarks, notes, highlights, continuous auto-scroll, backup/restore.
3. EPUB, HTML, RTF, DOCX.
4. Offline Arabic OCR.
