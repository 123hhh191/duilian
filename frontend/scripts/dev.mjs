import { spawn } from 'node:child_process'
import { once } from 'node:events'
import { fileURLToPath } from 'node:url'
import { setTimeout } from 'node:timers/promises'
import { loadEnv } from 'vite'

const frontend = fileURLToPath(new URL('../', import.meta.url))
const backend = fileURLToPath(new URL('../../backend/', import.meta.url))
const vite = fileURLToPath(new URL('../node_modules/vite/bin/vite.js', import.meta.url))
const jar = fileURLToPath(new URL('../../backend/target/couplet-studio-0.1.0-SNAPSHOT.jar', import.meta.url))
const localTarget = 'http://127.0.0.1:8080'
const { COUPLET_LOCAL_API_TARGET, COUPLET_API_TARGET } = loadEnv('development', frontend, 'COUPLET_')
const target = COUPLET_LOCAL_API_TARGET || COUPLET_API_TARGET || localTarget
const healthUrl = new URL('/api/v1/health', target)

let backendProcess
let viteProcess

async function backendIsReady() {
  try {
    const response = await fetch(healthUrl, { signal: AbortSignal.timeout(1200) })
    return response.ok && (await response.json()).status === 'UP'
  } catch {
    return false
  }
}

async function startLocalBackend() {
  const isWindows = process.platform === 'win32'
  const command = isWindows ? 'cmd.exe' : 'mvn'
  const args = isWindows
    ? ['/d', '/c', 'mvn.cmd -B -Plocal-db package']
    : ['-B', '-Plocal-db', 'package']
  const build = spawn(command, args, { cwd: backend, stdio: 'inherit' })
  const [code] = await once(build, 'exit')
  if (code !== 0) throw new Error('Spring Boot 构建失败，请检查上方 Maven 日志。')

  backendProcess = spawn('java', ['-jar', jar, '--spring.profiles.active=local', '--server.port=8080'], {
    cwd: backend,
    stdio: 'inherit',
  })
  await once(backendProcess, 'spawn')

  const deadline = Date.now() + 40_000
  while (Date.now() < deadline) {
    if (backendProcess.exitCode !== null) break
    if (await backendIsReady()) return
    await setTimeout(350)
  }
  throw new Error(`后端未能在 ${healthUrl.origin} 就绪，请检查 Spring Boot 日志和端口占用。`)
}

for (const signal of ['SIGINT', 'SIGTERM']) {
  process.once(signal, () => {
    viteProcess?.kill()
    backendProcess?.kill()
  })
}

try {
  if (!(await backendIsReady())) {
    if (target !== localTarget) throw new Error(`配置的后端尚未就绪：${healthUrl}`)
    console.log('正在启动本地 Spring Boot 后端。')
    await startLocalBackend()
  }
  viteProcess = spawn(process.execPath, [vite, ...process.argv.slice(2)], {
    cwd: frontend,
    stdio: 'inherit',
    env: { ...process.env, COUPLET_API_TARGET: target },
  })
  const [code] = await once(viteProcess, 'exit')
  process.exitCode = code ?? 0
} catch (error) {
  console.error(error instanceof Error ? error.message : error)
  process.exitCode = 1
} finally {
  backendProcess?.kill()
}
