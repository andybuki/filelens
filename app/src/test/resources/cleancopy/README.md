# Clean-copy fixtures

Small documents used by `CleanCopyUseCaseTest`. Each one carries the author
name `Jane Secret-Author` in its document properties.

| File | What it contains |
| --- | --- |
| `author.docx` | `docProps/core.xml` (creator, lastModifiedBy, title, keywords, dates, revision), `docProps/app.xml`, and a `docProps/custom.xml` property, wired up in `[Content_Types].xml` and `_rels/.rels` |
| `author.xlsx` | core + app properties (written by openpyxl, which puts `[Content_Types].xml` last) |
| `author.pptx` | core + app properties |
| `author.pdf` | Info dictionary (Author, Title, Subject, Keywords, Creator, Producer, CreationDate, ModDate), an XMP `/Metadata` stream, and an incremental update, so an older Info dictionary is still in the bytes |
| `encrypted.pdf` | `author.pdf` encrypted with RC4-128 and an empty user password |

They were generated with python-docx, openpyxl, python-pptx and pypdf. Keep
them small; if you regenerate them, check that the tests' sanity assertions
(the author is present in the original) still hold.
