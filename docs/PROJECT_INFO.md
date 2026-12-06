# MEDAD — project information

- Package: `com.medad.reader`
- Architecture: MVVM. `data/` (Room, DataStore, repositories), `domain/` (format detection, text decoding, sorting), `reader/` (PDF session, reader view model and screens), `ui/` (app view model, library, lists, settings, theme).
- Manual dependency wiring through `MedadApplication` (Hilt is not needed at this size).
- Database: Room v1, one table `documents`. Later phases add tables with explicit migrations.
- PDF: `android.graphics.pdf.PdfRenderer`, serialized by a mutex, bitmap cache capped at 1/6 of the heap (max 96 MB), width capped at 2200 px.
- TXT: whole file read (max 25 MB), split into paragraphs, rendered lazily.

## Roadmap
2. In-document search, bookmarks, notes, highlights, continuous auto-scroll, backup/restore.
3. EPUB, HTML, RTF, DOCX.
4. Offline Arabic OCR.
