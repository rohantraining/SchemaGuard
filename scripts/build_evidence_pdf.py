"""Render the generated SchemaGuard evidence Markdown as an uploadable PDF."""
import argparse
import html
import re
from pathlib import Path
from reportlab.lib import colors
from reportlab.lib.enums import TA_LEFT
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import inch
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer

parser = argparse.ArgumentParser()
parser.add_argument("--input", default="artifacts/SchemaGuard-Codex-Evidence.md")
parser.add_argument("--output", default="output/pdf/SchemaGuard-Codex-Evidence.pdf")
args = parser.parse_args()
destination = Path(args.output)
destination.parent.mkdir(parents=True, exist_ok=True)
source = Path(args.input).read_text(encoding="utf-8")
styles = getSampleStyleSheet()
body = ParagraphStyle("EvidenceBody", parent=styles["BodyText"], fontName="Helvetica",
                      fontSize=10, leading=15, spaceAfter=6, splitLongWords=True,
                      textColor=colors.HexColor("#23344a"))
h1 = ParagraphStyle("EvidenceTitle", parent=body, fontName="Helvetica-Bold",
                    fontSize=23, leading=28, spaceAfter=14, textColor=colors.HexColor("#153c49"))
h2 = ParagraphStyle("EvidenceHeading", parent=body, fontName="Helvetica-Bold",
                    fontSize=15, leading=20, spaceBefore=12, spaceAfter=7,
                    textColor=colors.HexColor("#176b68"), keepWithNext=True)
h3 = ParagraphStyle("EvidenceSubheading", parent=h2, fontSize=12, leading=16)
bullet = ParagraphStyle("EvidenceBullet", parent=body, leftIndent=12, firstLineIndent=-9)
def clean(text):
    return (text.replace("—", "-").replace("–", "-").replace("’", "'")
            .replace("“", '"').replace("”", '"').replace("→", " to "))
def markup(text):
    text = html.escape(clean(text))
    text = re.sub(r"\*\*(.*?)\*\*", r"<b>\1</b>", text)
    text = re.sub(r"`([^`]+)`", r'<font name="Courier">\1</font>', text)
    return text

story = []
for line in source.splitlines():
    line = line.strip()
    if not line:
        story.append(Spacer(1, 4))
    elif line.startswith("# "):
        story.append(Paragraph(markup(line[2:]), h1))
    elif line.startswith("## "):
        story.append(Paragraph(markup(line[3:]), h2))
    elif line.startswith("### "):
        story.append(Paragraph(markup(line[4:]), h3))
    elif line.startswith("|"):
        cells = [x.strip() for x in line.strip("|").split("|")]
        if all(re.fullmatch(r"[: -]+", x) for x in cells):
            continue
        if len(cells) == 2:
            story.append(Paragraph("<b>" + markup(cells[0]) + "</b> - " + markup(cells[1]), body))
        else:
            story.append(Paragraph(markup(" | ".join(cells)), body))
    elif line.startswith("- "):
        story.append(Paragraph("- " + markup(line[2:]), bullet))
    else:
        story.append(Paragraph(markup(line), body))

def page(canvas, doc):
    canvas.saveState()
    canvas.setStrokeColor(colors.HexColor("#c8d9dc"))
    canvas.line(48, 40, 564, 40)
    canvas.setFont("Helvetica", 8)
    canvas.setFillColor(colors.HexColor("#52677a"))
    canvas.drawString(48, 27, "SchemaGuard | Codex evidence")
    canvas.drawRightString(564, 27, str(doc.page))
    canvas.restoreState()

doc = SimpleDocTemplate(str(destination), pagesize=(612, 792), leftMargin=48,
                        rightMargin=48, topMargin=46, bottomMargin=55,
                        title="SchemaGuard Codex Evidence Pack")
doc.build(story, onFirstPage=page, onLaterPages=page)
if destination.stat().st_size > 10_000_000:
    raise SystemExit("PDF exceeds the 10 MB upload limit")
print(f"Created {destination} ({destination.stat().st_size} bytes)")

