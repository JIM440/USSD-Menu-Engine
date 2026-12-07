"""Build the editable guide from its repository Markdown source.

Run with the bundled document Python runtime resolved by the workspace loader.
"""
import re
import argparse
from pathlib import Path
from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn

ROOT = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser()
parser.add_argument('--source', default='docs/report/codebase-guide.md')
parser.add_argument('--output', default='docs/report/USSD Menu Machine Codebase Guide.docx')
parser.add_argument('--profile', choices=['developer', 'client'], default='developer')
args = parser.parse_args()
SOURCE = ROOT / args.source
OUTPUT = ROOT / args.output
doc = Document()
section = doc.sections[0]
section.page_width, section.page_height = Inches(8.5), Inches(11)
section.top_margin = section.bottom_margin = Inches(.7)
section.left_margin = section.right_margin = Inches(.75)
section.footer_distance = Inches(.3)
styles = doc.styles
for name in ['Normal', 'Title', 'Subtitle', 'Heading 1', 'Heading 2', 'Heading 3']:
    style = styles[name]
    style.font.name = 'Calibri'
    style.font.color.rgb = RGBColor(0, 0, 0)
    style.font.underline = False
normal = styles['Normal']
normal.font.size = Pt(11)
normal.paragraph_format.line_spacing = 1.04
normal.paragraph_format.space_after = Pt(6)
normal.paragraph_format.widow_control = True
for name, size, before, after in [('Title', 27, 0, 12), ('Heading 1', 20, 0, 10), ('Heading 2', 13, 9, 5)]:
    s = styles[name]
    s.font.size = Pt(size)
    s.font.bold = name != 'Title'
    s.paragraph_format.space_before = Pt(before)
    s.paragraph_format.space_after = Pt(after)
    s.paragraph_format.keep_with_next = True

def text(paragraph, content):
    for token in re.split(r'(`[^`]+`|\*\*[^*]+\*\*)', content):
        if not token:
            continue
        if token.startswith('`'):
            run = paragraph.add_run(token[1:-1]); run.font.name = 'Consolas'; run.font.size = Pt(10)
        elif token.startswith('**'):
            paragraph.add_run(token[2:-2]).bold = True
        else:
            paragraph.add_run(token)

widths_by_chapter = {
    1: [1.4, 3.2, 2.4], 2: [1.65, 1.5, 3.85], 3: [1.35, 3.6, 2.05],
    5: [1.55, 5.45], 7: [1.45, 3.05, 2.5], 8: [2.65, 2.25, 2.1],
    9: [1.85, 5.15], 10: [2.6, 4.4], 11: [2.3, 4.7]
}

def table(rows, chapter):
    widths = ([2.6,2.2,2.2] if len(rows[0])==3 else [2.25,4.75]) if args.profile=='client' else widths_by_chapter.get(chapter, [7 / len(rows[0])] * len(rows[0]))
    t = doc.add_table(rows=0, cols=len(rows[0]))
    t.autofit = False
    for col, width in zip(t.columns, widths): col.width = Inches(width)
    borders = OxmlElement('w:tblBorders')
    for edge in ['top', 'left', 'bottom', 'right', 'insideH', 'insideV']:
        e = OxmlElement('w:' + edge)
        for key, value in [('val', 'single'), ('sz', '4'), ('color', 'D9D9D9')]: e.set(qn('w:' + key), value)
        borders.append(e)
    t._tbl.tblPr.append(borders)
    for index, values in enumerate(rows):
        row = t.add_row()
        trpr = row._tr.get_or_add_trPr()
        trpr.append(OxmlElement('w:cantSplit'))
        if index == 0: trpr.append(OxmlElement('w:tblHeader'))
        for col, (cell, value, width) in enumerate(zip(row.cells, values, widths)):
            cell.width = Inches(width)
            cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
            props = cell._tc.get_or_add_tcPr()
            shade = OxmlElement('w:shd'); shade.set(qn('w:fill'), '203F52' if index == 0 else ('F3F6F8' if index % 2 == 0 else 'FFFFFF')); props.append(shade)
            margins = OxmlElement('w:tcMar')
            for edge, val in [('top', '65'), ('bottom', '65'), ('left', '85'), ('right', '85')]:
                m = OxmlElement('w:' + edge); m.set(qn('w:w'), val); m.set(qn('w:type'), 'dxa'); margins.append(m)
            props.append(margins)
            p = cell.paragraphs[0]
            if args.profile=='client' and len(rows[0])==3 and col>0: p.alignment=WD_ALIGN_PARAGRAPH.CENTER
            p.paragraph_format.space_after = Pt(1)
            p.paragraph_format.line_spacing = 1.02
            p.paragraph_format.keep_with_next = False
            text(p, value)
            for run in p.runs:
                run.font.size = Pt(10)
                run.font.color.rgb = RGBColor.from_string('FFFFFF' if index == 0 else '000000')
                run.bold = index == 0
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(2)
    p.paragraph_format.line_spacing = Pt(3)
    p.add_run().font.size = Pt(3)

lines = SOURCE.read_text(encoding='utf-8').splitlines()
chapter = 1
pending_break = False
i = 0
while i < len(lines):
    line = lines[i]
    if not line.strip(): i += 1; continue
    if line == '<!-- pagebreak -->':
        pending_break = True; i += 1; continue
    if line.startswith('```'):
        code = []; i += 1
        while i < len(lines) and not lines[i].startswith('```'):
            code.append(lines[i]); i += 1
        p = doc.add_paragraph()
        p.paragraph_format.keep_together = True
        p.paragraph_format.line_spacing = Pt(11)
        p.paragraph_format.space_after = Pt(7)
        run = p.add_run('\n'.join(code)); run.font.name = 'Consolas'; run.font.size = Pt(9)
        i += 1; continue
    if line.startswith('!['):
        match=re.fullmatch(r'!\[(.*?)\]\((.*?)\)',line)
        if not match: raise ValueError('Invalid image reference')
        p=doc.add_paragraph();p.alignment=WD_ALIGN_PARAGRAPH.CENTER;p.paragraph_format.keep_with_next=True
        shape=p.add_run().add_picture(str((SOURCE.parent/match.group(2)).resolve()),width=Inches(6.25))
        shape._inline.docPr.set('descr',match.group(1))
        caption=doc.add_paragraph(match.group(1));caption.paragraph_format.keep_with_next=False
        for r in caption.runs:r.font.size=Pt(9)
        i+=1;continue
    if line.startswith('|'):
        rows = []
        while i < len(lines) and lines[i].startswith('|'):
            values = [v.strip() for v in lines[i].strip('|').split('|')]
            if not all(re.fullmatch(r':?-+:?', v) for v in values): rows.append(values)
            i += 1
        table(rows, chapter); continue
    if line.startswith('# '): doc.add_paragraph(line[2:], 'Title')
    elif line.startswith('## '):
        numbered=re.match(r'## (\d+)',line)
        chapter = int(numbered.group(1)) if numbered else chapter+1
        heading = doc.add_paragraph(line[3:], 'Heading 1')
        if pending_break: heading.paragraph_format.page_break_before = True
        pending_break = False
    elif line.startswith('### '):
        heading=doc.add_paragraph(line[4:], 'Heading 2')
        if pending_break:heading.paragraph_format.page_break_before=True
        pending_break=False
    else:
        p = doc.add_paragraph()
        if re.match(r'^\d+\. ', line):
            p.paragraph_format.left_indent = Inches(.2)
            p.paragraph_format.first_line_indent = Inches(-.2)
            p.paragraph_format.space_after = Pt(3)
        text(p, line)
    i += 1

footer = section.footer.paragraphs[0]
footer.alignment = WD_ALIGN_PARAGRAPH.RIGHT
footer.add_run('Page ')
for field in ['PAGE', 'NUMPAGES']:
    if field == 'NUMPAGES': footer.add_run(' of ')
    element = OxmlElement('w:fldSimple'); element.set(qn('w:instr'), field); footer._p.append(element)
for r in footer.runs: r.font.size = Pt(9); r.font.color.rgb = RGBColor(0, 0, 0)
doc.core_properties.title = next(line[2:] for line in lines if line.startswith('# '))
doc.core_properties.subject = 'Project problem solution and tools for MTN technical evaluation' if args.profile=='client' else 'Tools architecture code structure and verification'
doc.core_properties.author = 'USSD Menu Machine project'
doc.core_properties.keywords = 'USSD Spring Boot Next.js PostgreSQL Redis developer guide'
for root in [doc._element, doc.styles.element]:
    for border in root.xpath('.//w:pBdr'):
        border.getparent().remove(border)
doc.save(OUTPUT)
print(OUTPUT)
