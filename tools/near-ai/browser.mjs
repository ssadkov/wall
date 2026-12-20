import { createGpuEvidenceVerifier, getSdkError, InferenceClient } from "@nearai/inference-sdk";

const model = "z-ai/glm-5.3-flash";
const nearOrigin = "https://cloud-api.near.ai/v1";
const proxyOrigin = "https://yieldai.app/agent/api/near/v1";
const gpuVerifierUrl = "https://cloud.near.ai/api/proxy/nras/v3/attest/gpu";
const fetchFromWebView = globalThis.fetch.bind(globalThis);
const MAX_TOOL_STEPS = 4;

const ZEREK_TOOLS = [
  {
    type: "function",
    function: {
      name: "get_my_wallet",
      description:
        "Read the user's own active wallet on this device: enabled coins, available/total/pending/unshielded balances, USD and approximate KZT portfolio totals, sync status, and receive addresses (never touches seed phrases or private keys). ALWAYS call this whenever the user asks about their own balance, assets, how much money they have, whether funds arrived, or what their receive address is.",
      parameters: {
        type: "object",
        properties: {},
        additionalProperties: false,
      },
    },
  },
  {
    type: "function",
    function: {
      name: "inspect_solana_address",
      description:
        "Inspect any Solana mainnet address, .sol domain, or Solscan/Solana Explorer link. Returns whether it is a normal personal wallet, empty brand-new wallet, SPL token mint, smart contract program, or token account; its SOL balance, priced token portfolio in USD from Yield AI, recent transaction count and last activity date, and whether it is in the user's saved contacts. ALWAYS call this tool whenever the user shares, pastes, scans, or shows in a screenshot any Solana address or .sol name.",
      parameters: {
        type: "object",
        properties: {
          address: {
            type: "string",
            description: "The Solana base58 address, .sol domain, solana: URI, or explorer URL.",
          },
        },
        required: ["address"],
        additionalProperties: false,
      },
    },
  },
  {
    type: "function",
    function: {
      name: "show_wallet_action",
      description:
        "Display an interactive Send or Receive action card right inside the chat so the user can open the real wallet form in one tap. Call whenever the user wants to send money, receive money, pay an invoice/address, or asks how to send or receive. Never call 'send' for a dangerous address (token_mint or program).",
      parameters: {
        type: "object",
        properties: {
          action: {
            type: "string",
            enum: ["send", "receive", "pay_other_chain", "receive_as_zec"],
            description:
              "send = standard wallet Send screen (supports prefilled address & amount); receive = standard wallet Receive screen; pay_other_chain = pay a public chain address privately from Shielded ZEC via NEAR Intents; receive_as_zec = receive from another chain into Shielded ZEC via NEAR Intents.",
          },
          title: {
            type: "string",
            description: "Optional short title in the user's language (max 60 chars).",
          },
          note: {
            type: "string",
            description: "Optional one-line explanation in the user's language (max 140 chars).",
          },
          address: {
            type: "string",
            description: "Optional verified recipient address to prefill when action is 'send'.",
          },
          amount: {
            type: "string",
            description: "Optional positive decimal amount to prefill (e.g. '25' or '0.5').",
          },
          tokenSymbol: {
            type: "string",
            description: "Optional short ticker label (e.g. 'USDC', 'SOL', 'ZEC').",
          },
        },
        required: ["action"],
        additionalProperties: false,
      },
    },
  },
];

let activePort = null;
let nextFetchId = 0;
let nextToolCallId = 0;
const pendingFetches = new Map();
const pendingTools = new Map();

function proxyFetch(url, method, headers, body) {
  return new Promise((resolve, reject) => {
    if (!activePort) {
      reject(new Error("NEAR AI bridge port not connected"));
      return;
    }
    const fetchId = ++nextFetchId;
    pendingFetches.set(fetchId, { resolve, reject });
    const plainHeaders = {};
    headers.forEach((value, key) => {
      plainHeaders[key] = value;
    });
    activePort.postMessage(
      JSON.stringify({
        type: "proxy_fetch",
        fetchId,
        url,
        method,
        headers: plainHeaders,
        body: typeof body === "string" ? body : undefined,
      })
    );
  });
}

function resolveProxyFetch({ fetchId, status, headers, body, error }) {
  const entry = pendingFetches.get(fetchId);
  if (!entry) return;
  pendingFetches.delete(fetchId);
  if (error) {
    entry.reject(new Error(error));
    return;
  }
  entry.resolve(new Response(body ?? "", { status: status ?? 502, headers: headers ?? {} }));
}

function invokeNativeTool(name, args) {
  return new Promise((resolve) => {
    if (!activePort) {
      resolve(JSON.stringify({ error: "Tool bridge disconnected" }));
      return;
    }
    const callId = ++nextToolCallId;
    pendingTools.set(callId, resolve);
    activePort.postMessage(
      JSON.stringify({
        type: "tool_call",
        callId,
        toolName: name,
        toolArguments: typeof args === "string" ? args : JSON.stringify(args ?? {}),
      })
    );
  });
}

function resolveNativeTool({ callId, result }) {
  const resolver = pendingTools.get(callId);
  if (!resolver) return;
  pendingTools.delete(callId);
  resolver(typeof result === "string" ? result : JSON.stringify({ error: "Empty tool result" }));
}

globalThis.fetch = async (input, init) => {
  let url = typeof input === "string" ? input : (input.url ?? input.href);
  const method = init?.method ?? (input instanceof Request ? input.method : "GET");
  const headers = new Headers(input instanceof Request ? input.headers : undefined);
  if (init?.headers) {
    new Headers(init.headers).forEach((value, key) => headers.set(key, value));
  }
  const body =
    init?.body ??
    (input instanceof Request && method !== "GET" && method !== "HEAD" ? await input.clone().text() : undefined);

  if (url.startsWith(nearOrigin)) {
    headers.delete("authorization");
    if (url.startsWith(`${nearOrigin}/chat/completions`) || url.startsWith(`${nearOrigin}/signature/`)) {
      const proxyUrl = `${proxyOrigin}${url.slice(nearOrigin.length)}`;
      return proxyFetch(proxyUrl, method, headers, body);
    }
    return fetchFromWebView(url, { method, headers, body });
  }

  const response = await fetchFromWebView(input, init);
  if (url === gpuVerifierUrl && response.ok) {
    // NRAS can issue a token whose not-before time is 1–2 seconds ahead. Give it time to
    // become valid before the SDK performs its unchanged signature and timestamp checks.
    await new Promise((resolve) => setTimeout(resolve, 3000));
  }
  return response;
};

const nearClient = new InferenceClient({
  baseUrl: nearOrigin,
  apiKey: "zerek-proxy",
  e2ee: true,
  attestationCacheTimeToLiveMs: 5 * 60 * 1000,
  modelVerification: {
    policy: { gpuEvidence: "required" },
    verifiers: { gpuEvidence: createGpuEvidenceVerifier({ nrasUrl: gpuVerifierUrl }) },
  },
});

function toWireMessages(messages) {
  return (messages ?? []).map((msg) => {
    if (msg.imageDataUrl) {
      const parts = [];
      if (msg.content) parts.push({ type: "text", text: msg.content });
      parts.push({ type: "image_url", image_url: { url: msg.imageDataUrl } });
      return { role: msg.role, content: parts };
    }
    return { role: msg.role, content: msg.content };
  });
}

async function runChatWithTools(id, initialMessages, publish) {
  const wireMessages = toWireMessages(initialMessages);
  let lastCompletion = null;

  for (let step = 0; step < MAX_TOOL_STEPS; step += 1) {
    const completion = await nearClient.chat.completions.create({
      model,
      messages: wireMessages,
      tools: ZEREK_TOOLS,
      max_tokens: 1200,
      reasoning_effort: "low",
    });
    lastCompletion = completion;
    const message = completion.choices[0]?.message;
    const toolCalls = Array.isArray(message?.tool_calls) ? message.tool_calls : [];

    if (toolCalls.length === 0) {
      return completion;
    }

    wireMessages.push({
      role: "assistant",
      content: message.content ?? null,
      tool_calls: toolCalls,
    });

    for (const tc of toolCalls.slice(0, 4)) {
      const fnName = tc?.function?.name ?? "";
      const fnArgs = tc?.function?.arguments ?? "{}";
      publish({ type: "tool_status", id, toolName: fnName });
      const toolResult = await invokeNativeTool(fnName, fnArgs);
      wireMessages.push({
        role: "tool",
        tool_call_id: tc.id,
        content: toolResult,
      });
    }
  }

  return lastCompletion;
}

async function handle({ id, operation, messages }, publish) {
  const started = performance.now();
  let stage = "attestation";
  try {
    const evidence = await nearClient.verify(model);
    const modelReports = evidence.models.length;
    if (!evidence.gateway || !modelReports) throw new Error("Missing attestation");
    if (operation === "verify") {
      publish({ type: "reply", id, modelReports, elapsedMs: Math.round(performance.now() - started) });
      return;
    }

    stage = "inference";
    const completion = await runChatWithTools(id, messages, publish);
    stage = "signature";
    const receipt = await nearClient.verifyResponse(completion.id);
    if (receipt.signatureKind !== "provider_tee") throw new Error("Unexpected response signer");
    stage = "inference";
    const answer = completion.choices[0]?.message?.content?.trim();
    if (!answer) throw new Error("Empty model answer");
    publish({
      type: "reply",
      id,
      modelReports,
      answer,
      signatureKind: receipt.signatureKind,
      elapsedMs: Math.round(performance.now() - started),
    });
  } catch (error) {
    const sdkError = getSdkError(error);
    const rawCode = sdkError?.failure?.code;
    const code = typeof rawCode === "string" && /^[a-z_.]{1,80}$/.test(rawCode) ? rawCode : "operation_failed";
    const rawStatus = sdkError?.failure?.details?.status ?? error?.status;
    const status = Number.isInteger(rawStatus) ? rawStatus : undefined;
    publish({ type: "reply", id, stage, code, status, elapsedMs: Math.round(performance.now() - started) });
  } finally {
    if (operation === "chat") nearClient.clearResponseCache();
  }
}

window.addEventListener(
  "message",
  (event) => {
    if (event.data !== "wall-near-ai" || event.ports.length !== 1) return;
    const port = event.ports[0];
    activePort = port;
    port.onmessage = (message) => {
      const data = JSON.parse(message.data);
      if (data.type === "proxy_fetch_response") {
        resolveProxyFetch(data);
        return;
      }
      if (data.type === "tool_result") {
        resolveNativeTool(data);
        return;
      }
      handle(data, (value) => port.postMessage(JSON.stringify(value)));
    };
    port.postMessage(JSON.stringify({ type: "ready", ready: true }));
  },
  { once: true }
);
