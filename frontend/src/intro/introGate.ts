// Set to false to remove the loading screen entirely; everything that waits on it continues at once.
export const INTRO_ENABLED = true

let resolveDone: () => void = () => {}

/** Resolves when the intro starts revealing the page (or immediately if the intro is disabled). */
export const introDone: Promise<void> = INTRO_ENABLED
  ? new Promise((resolve) => {
      resolveDone = resolve
      // Failsafe: never leave the page waiting on an intro that didn't run.
      window.setTimeout(resolve, 12_000)
    })
  : Promise.resolve()

export function finishIntro() {
  resolveDone()
}
