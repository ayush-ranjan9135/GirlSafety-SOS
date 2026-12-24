// Makes the public privacy and terms pages from docs/. Run from the project root: node firebase/build-pages.mjs
// Refuses while a text is still a draft or has [open parts], so an unfinished policy cannot be published by mistake.
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';

const PAGES = [['docs/PRIVACY_POLICY.md', 'privacy'], ['docs/TERMS.md', 'terms']];
const escape = text => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const inline = text => escape(text).replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
  .replace(/https:\/\/[^\s<]+[^\s<.,)]/g, url => `<a href="${url}">${url}</a>`);

export function problems(markdown) {
  return [...(/^> \*\*Draft/m.test(markdown) ? ['the draft note at the top'] : []), ...(markdown.match(/\[[^\]]+\]/g) || [])];
}

export function html(markdown) {
  const blocks = markdown.replace(/\r/g, '').trim().split(/\n(?=#)|\n\s*\n|\n(?=- |\d+\. )/).map(block => block.trim()).filter(Boolean);
  const title = blocks[0].replace(/^# /, '');
  let body = '', list = '';
  for (const block of blocks) {
    const [, mark, rest] = /^(##? |- |\d+\. )?([\s\S]*)$/.exec(block);
    const kind = !mark || mark.startsWith('#') ? '' : mark === '- ' ? 'ul' : 'ol';
    if (kind !== list) body += (list && `</${list}>\n`) + (kind && `<${kind}>\n`);
    list = kind;
    const tag = kind ? 'li' : mark === '# ' ? 'h1' : mark ? 'h2' : 'p';
    body += `<${tag}>${inline(rest.replace(/\s*\n\s*/g, ' '))}</${tag}>\n`;
  }
  if (list) body += `</${list}>\n`;
  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="color-scheme" content="light dark">
  <title>${escape(title)}</title>
  <link rel="icon" href="/logo.png">
  <link rel="stylesheet" href="/account/style.css">
  <link rel="stylesheet" href="/text.css">
</head>
<body>
  <main>
    <header><img src="/logo.png" width="48" height="48" alt=""><span>Girls Safety</span></header>
    <section>
${body}    </section>
  </main>
</body>
</html>
`;
}

if (process.argv[1]?.endsWith('build-pages.mjs')) {
  const texts = PAGES.map(([file, folder]) => ({ file, folder, text: readFileSync(file, 'utf8') }));
  const open = texts.flatMap(({ file, text }) => problems(text).map(problem => `  ${file}: ${problem}`));
  if (open.length) {
    console.error('Not made. Still open:\n' + open.join('\n'));
    process.exit(1);
  }
  for (const { folder, text } of texts) {
    mkdirSync('firebase/hosting/' + folder, { recursive: true });
    writeFileSync(`firebase/hosting/${folder}/index.html`, html(text));
    console.log(`firebase/hosting/${folder}/index.html`);
  }
}
