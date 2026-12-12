#!/usr/bin/env node
/**
 * Validates Android string resource parity across all values-* locales
 * against values/strings.xml and values/strings_features.xml.
 *
 * Checks:
 *  1. Well-formed XML (no unescaped quotes/ampersands/broken tags)
 *  2. Zero missing translatable <string> keys
 *  3. Zero missing <plurals> keys and valid CLDR quantity sets
 *  4. Matching printf format specifiers (%1$s, %2$d, etc.) between base and locale
 *
 * Usage:
 *   node android/scripts/check-i18n.mjs
 *   node android/scripts/check-i18n.mjs --dump-missing values-es
 */

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const resDir = path.resolve(__dirname, "../app/src/main/res");
const FILES = ["strings.xml", "strings_features.xml"];

const REQUIRED_PLURAL_QUANTITIES = {
  "values-ar": ["zero", "one", "two", "few", "many", "other"],
  "values-de": ["one", "other"],
  "values-es": ["one", "other"],
  "values-fr": ["one", "other"],
  "values-hi": ["one", "other"],
  "values-in": ["other"],
  "values-it": ["one", "other"],
  "values-ja": ["other"],
  "values-ko": ["other"],
  "values-nl": ["one", "other"],
  "values-pl": ["one", "few", "many", "other"],
  "values-pt-rBR": ["one", "other"],
  "values-ru": ["one", "few", "many", "other"],
  "values-tr": ["one", "other"],
  "values-vi": ["other"],
  "values-zh-rCN": ["other"],
};

function parseXmlResources(filePath) {
  const raw = fs.readFileSync(filePath, "utf8");
  // Strip XML comments
  const xml = raw.replace(/<!--[\s\S]*?-->/g, "");

  const strings = new Map();
  const plurals = new Map();
  const errors = [];

  // Match <string ...>...</string>
  const strRe = /<string\b([^>]*)>([\s\S]*?)<\/string>/g;
  let m;
  while ((m = strRe.exec(xml)) !== null) {
    const attrs = m[1];
    const value = m[2];
    const nameMatch = attrs.match(/\bname="([^"]+)"/);
    if (!nameMatch) {
      errors.push(`String element missing name attribute`);
      continue;
    }
    const name = nameMatch[1];
    const translatable = !/\btranslatable="false"/.test(attrs);
    if (strings.has(name)) {
      errors.push(`Duplicate <string name="${name}">`);
    }
    // Check unescaped single quotes (Android requires \' unless wrapped in double quotes)
    const trimmed = value.trim();
    const isDoubleQuoted = trimmed.startsWith('"') && trimmed.endsWith('"');
    if (!isDoubleQuoted && /(^|[^\\])'/.test(value)) {
      errors.push(`Unescaped single quote in <string name="${name}">`);
    }
    // Check raw unescaped ampersands (not &amp; &lt; &gt; &quot; &apos; &#...)
    if (/&(?!amp;|lt;|gt;|quot;|apos;|#\d+;|#x[0-9a-fA-F]+;)/.test(value)) {
      errors.push(`Unescaped '&' in <string name="${name}">`);
    }
    strings.set(name, { value, translatable });
  }

  // Match <plurals name="...">...</plurals>
  const plRe = /<plurals\b([^>]*)>([\s\S]*?)<\/plurals>/g;
  while ((m = plRe.exec(xml)) !== null) {
    const attrs = m[1];
    const body = m[2];
    const nameMatch = attrs.match(/\bname="([^"]+)"/);
    if (!nameMatch) continue;
    const name = nameMatch[1];
    const items = new Map();
    const itemRe = /<item\b[^>]*\bquantity="([^"]+)"[^>]*>([\s\S]*?)<\/item>/g;
    let im;
    while ((im = itemRe.exec(body)) !== null) {
      const qty = im[1];
      const val = im[2];
      const trimmed = val.trim();
      const isDoubleQuoted = trimmed.startsWith('"') && trimmed.endsWith('"');
      if (!isDoubleQuoted && /(^|[^\\])'/.test(val)) {
        errors.push(`Unescaped single quote in <plurals name="${name}">[${qty}]`);
      }
      if (/&(?!amp;|lt;|gt;|quot;|apos;|#\d+;|#x[0-9a-fA-F]+;)/.test(val)) {
        errors.push(`Unescaped '&' in <plurals name="${name}">[${qty}]`);
      }
      items.set(qty, val);
    }
    plurals.set(name, items);
  }

  return { strings, plurals, errors };
}

function extractFormatSpecifiers(str) {
  // Match Android/Java printf format specifiers like %1$s, %2$d, %,d, %s, %d, %.1f (ignore %%)
  const cleaned = str.replace(/%%/g, "");
  const matches = cleaned.match(/%(?:\d+\$)?[-#+0,(]*(?:\d+)?(?:\.\d+)?[a-zA-Z]/g) || [];
  return matches.sort();
}

const args = process.argv.slice(2);
const dumpIdx = args.indexOf("--dump-missing");
const dumpLocale = dumpIdx >= 0 ? args[dumpIdx + 1] : null;

const localeDirs = fs
  .readdirSync(resDir)
  .filter((d) => d.startsWith("values-") && d !== "values-v31")
  .sort();

let totalIssues = 0;

for (const fileName of FILES) {
  const basePath = path.join(resDir, "values", fileName);
  const base = parseXmlResources(basePath);
  if (base.errors.length > 0) {
    console.error(`ERROR in values/${fileName}:`, base.errors);
    totalIssues += base.errors.length;
  }

  const translatableKeys = [...base.strings.entries()]
    .filter(([, meta]) => meta.translatable)
    .map(([k]) => k);

  for (const loc of localeDirs) {
    if (dumpLocale && loc !== dumpLocale) continue;
    const locPath = path.join(resDir, loc, fileName);
    if (!fs.existsSync(locPath)) {
      console.error(`MISSING FILE: ${loc}/${fileName}`);
      totalIssues++;
      continue;
    }
    const parsed = parseXmlResources(locPath);
    const missingStrings = translatableKeys.filter((k) => !parsed.strings.has(k));
    const missingPlurals = [...base.plurals.keys()].filter((k) => !parsed.plurals.has(k));
    const formatMismatches = [];
    const pluralQtyIssues = [];

    for (const k of translatableKeys) {
      if (!parsed.strings.has(k)) continue;
      const baseSpecs = extractFormatSpecifiers(base.strings.get(k).value);
      const locSpecs = extractFormatSpecifiers(parsed.strings.get(k).value);
      if (baseSpecs.join("|") !== locSpecs.join("|")) {
        formatMismatches.push(`${k}: base=[${baseSpecs.join(",")}] vs ${loc}=[${locSpecs.join(",")}]`);
      }
    }

    const reqQtys = REQUIRED_PLURAL_QUANTITIES[loc] || ["other"];
    for (const [k, baseItems] of base.plurals.entries()) {
      if (!parsed.plurals.has(k)) continue;
      const locItems = parsed.plurals.get(k);
      for (const q of reqQtys) {
        if (!locItems.has(q)) {
          pluralQtyIssues.push(`${k}: missing quantity="${q}"`);
        }
      }
      const baseOtherSpecs = extractFormatSpecifiers(baseItems.get("other") || "");
      for (const [q, val] of locItems.entries()) {
        const locSpecs = extractFormatSpecifiers(val);
        if (baseOtherSpecs.join("|") !== locSpecs.join("|")) {
          // Allow "one" in languages where singular omits %1$d? No, require matching or warn if mismatch
          if (!(q === "one" && locSpecs.length === 0 && baseOtherSpecs.length === 1)) {
            formatMismatches.push(`plurals/${k}[${q}]: base=[${baseOtherSpecs.join(",")}] vs ${loc}=[${locSpecs.join(",")}]`);
          }
        }
      }
    }

    if (dumpLocale) {
      console.log(`\n=== ${loc}/${fileName}: ${missingStrings.length} missing strings, ${missingPlurals.length} missing plurals ===`);
      for (const k of missingStrings) {
        console.log(`  <string name="${k}">${base.strings.get(k).value}</string>`);
      }
      for (const k of missingPlurals) {
        console.log(`  <plurals name="${k}">`);
        for (const [q, v] of base.plurals.get(k).entries()) {
          console.log(`    <item quantity="${q}">${v}</item>`);
        }
        console.log(`  </plurals>`);
      }
      continue;
    }

    const issues =
      parsed.errors.length +
      missingStrings.length +
      missingPlurals.length +
      formatMismatches.length +
      pluralQtyIssues.length;

    if (issues > 0) {
      totalIssues += issues;
      console.log(
        `FAIL ${loc}/${fileName}: missingStrings=${missingStrings.length}, missingPlurals=${missingPlurals.length}, formatMismatches=${formatMismatches.length}, pluralQtyIssues=${pluralQtyIssues.length}, xmlErrors=${parsed.errors.length}`
      );
      if (parsed.errors.length) console.log("  xmlErrors:", parsed.errors.slice(0, 5));
      if (formatMismatches.length) console.log("  formatMismatches:", formatMismatches.slice(0, 5));
      if (pluralQtyIssues.length) console.log("  pluralQtyIssues:", pluralQtyIssues.slice(0, 5));
    }
  }
}

if (!dumpLocale) {
  if (totalIssues === 0) {
    console.log(`OK: All ${localeDirs.length} locales pass parity & format checks across ${FILES.join(", ")}.`);
    process.exit(0);
  } else {
    console.error(`\nTotal i18n issues found: ${totalIssues}`);
    process.exit(1);
  }
}
