import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { defineConfig, minify } from 'vite';
import { transform as transformCss } from 'lightningcss';
import { SourceMapGenerator } from 'source-map-js';
import { legacyScripts, legacyStylesheets } from './legacy-assets.js';

const staticDir = fileURLToPath(new URL('../src/main/resources/static/', import.meta.url));

// Maven adds this directory to the jar's resources, so the bundles are served from /dist/.
// dist/ sits next to css/, so the stylesheets' relative "../media/" URLs still resolve.
const outDir = fileURLToPath(new URL('../target/frontend/static/dist/', import.meta.url));

/**
 * Joins files in order and builds a source map that maps each line back to its file, so the
 * minified bundle can still be debugged against the original sources.
 */
function concatenateWithMap(paths, outputName, separator) {
  const map = new SourceMapGenerator({ file: outputName, sourceRoot: '/' });
  let code = '';
  let line = 1;
  for (const path of paths) {
    const source = readFileSync(staticDir + path, 'utf8');
    map.setSourceContent(path, source);
    const lineCount = source.split('\n').length;
    for (let i = 1; i <= lineCount; i++) {
      map.addMapping({ source: path, original: { line: i, column: 0 }, generated: { line: line + i - 1, column: 0 } });
    }
    code += source + separator;
    line += lineCount - 1 + separator.split('\n').length - 1;
  }
  return { code, map: map.toJSON() };
}

/** Bundles the legacy classic scripts and stylesheets the way wro4j did: concatenated and minified. */
function legacyBundles() {
  const entryId = '\0legacy-entry';
  return {
    name: 'ogp-legacy-bundles',
    resolveId: (id) => (id === entryId ? id : null),
    load: (id) => (id === entryId ? '' : null),
    async generateBundle(_options, bundle) {
      // Vite needs an entry; the empty one only exists to satisfy that.
      for (const [fileName, output] of Object.entries(bundle)) {
        if (output.type === 'chunk' && output.facadeModuleId === entryId) delete bundle[fileName];
      }

      // ";\n" keeps a file that lacks a trailing semicolon from running into the next one.
      const scripts = concatenateWithMap(legacyScripts, 'ogp.js', ';\n');
      // Classic scripts, not a module: keep top-level names, since the files share them as globals.
      const minifiedJs = await minify('ogp.js', scripts.code, {
        module: false,
        compress: true,
        mangle: { toplevel: false },
        sourcemap: true,
        inputMap: scripts.map,
      });
      if (minifiedJs.errors.length) {
        this.error(`minifying ogp.js failed: ${minifiedJs.errors.map((e) => e.message).join('; ')}`);
      }
      this.emitFile({ type: 'asset', fileName: 'ogp.js', source: `${minifiedJs.code}\n//# sourceMappingURL=ogp.js.map\n` });
      this.emitFile({ type: 'asset', fileName: 'ogp.js.map', source: JSON.stringify(minifiedJs.map) });

      const styles = concatenateWithMap(legacyStylesheets, 'ogp.css', '\n');
      const minifiedCss = transformCss({
        filename: 'ogp.css',
        code: Buffer.from(styles.code),
        minify: true,
        sourceMap: true,
        inputSourceMap: JSON.stringify(styles.map),
      });
      this.emitFile({ type: 'asset', fileName: 'ogp.css', source: `${minifiedCss.code}\n/*# sourceMappingURL=ogp.css.map */\n` });
      this.emitFile({ type: 'asset', fileName: 'ogp.css.map', source: minifiedCss.map.toString() });
    },
  };
}

export default defineConfig({
  // Nothing is copied from a public directory; Spring Boot serves static/ itself.
  publicDir: false,
  plugins: [legacyBundles()],
  build: {
    outDir,
    emptyOutDir: true,
    rollupOptions: { input: { legacy: '\0legacy-entry' } },
  },
});
