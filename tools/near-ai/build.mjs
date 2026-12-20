import { createHash } from "node:crypto";
import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { build } from "esbuild";

const here = dirname(fileURLToPath(import.meta.url));
const result = await build({
  absWorkingDir: here,
  entryPoints: ["browser.mjs"],
  bundle: true,
  minify: true,
  platform: "browser",
  format: "iife",
  target: "chrome110",
  legalComments: "eof",
  metafile: true,
  write: false,
});

const script = result.outputFiles[0].text.replace(/<\/script/gi, "<\\/script");
const hash = createHash("sha256").update(script).digest("base64");
const hosts = [
  "https://cloud-api.near.ai", "https://cloud.near.ai", "https://nras.attestation.nvidia.com",
  "https://api.trustedservices.intel.com", "https://certificates.trustedservices.intel.com", "https://kdsintf.amd.com",
];
const csp = `default-src 'none'; script-src 'sha256-${hash}' 'wasm-unsafe-eval'; connect-src ${hosts.join(" ")}; base-uri 'none'; form-action 'none'`;
const out = resolve(here, "../../walletkit/src/main/assets/near-ai");
mkdirSync(out, { recursive: true });
writeFileSync(join(out, "verifier.html"), `<!doctype html><meta charset="UTF-8"><meta http-equiv="Content-Security-Policy" content="${csp}"><script>${script}</script>\n`);

const packageRoots = new Set();
for (const [path, input] of Object.entries(Object.values(result.metafile.outputs)[0].inputs)) {
  const relative = path.replaceAll("\\", "/");
  if (input.bytesInOutput === 0 || !relative.startsWith("node_modules/")) continue;
  const pkg = relative.match(/^(.*\bnode_modules\/(?:@[^/]+\/)?[^/]+)\//)?.[1];
  if (pkg) packageRoots.add(pkg);
}
const notices = [...packageRoots].sort().map((root) => {
  const path = join(here, root);
  const manifest = JSON.parse(readFileSync(join(path, "package.json"), "utf8"));
  const names = readdirSync(path).filter((file) => /^(license|licence|copying|notice)(\.|$)/i.test(file));
  const texts = names.filter((name) => existsSync(join(path, name))).map((name) => readFileSync(join(path, name), "utf8").trim());
  return [`${manifest.name} ${manifest.version} (${manifest.license ?? "see license"})`, ...texts].join("\n\n");
});
writeFileSync(join(out, "THIRD-PARTY.txt"), `${notices.join("\n\n---\n\n")}\n`);
