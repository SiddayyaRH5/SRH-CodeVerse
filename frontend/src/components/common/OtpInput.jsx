import { useEffect, useRef } from "react"

/** Six-digit OTP input with paste, auto-advance, backspace navigation and keyboard support. */
export default function OtpInput({
  value = "",
  onChange,
  disabled = false,
  loading = false,
  error = false,
  idPrefix = "otp",
}) {
  const refs = useRef([])
  const digits = Array.from({ length: 6 }, (_, i) => value[i] || "")

  useEffect(() => {
    if (!disabled && !loading) refs.current[0]?.focus()
    // Focus only when the component first becomes interactive.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const emit = (next) => onChange?.(next.join("").slice(0, 6))

  const handleChange = (index, raw) => {
    const numbers = raw.replace(/\D/g, "")
    if (!numbers) {
      const next = [...digits]
      next[index] = ""
      emit(next)
      return
    }
    const next = [...digits]
    for (let i = 0; i < numbers.length && index + i < 6; i++) {
      next[index + i] = numbers[i]
    }
    emit(next)
    const focusIndex = Math.min(index + numbers.length, 5)
    refs.current[focusIndex]?.focus()
  }

  const handleKeyDown = (index, event) => {
    if (event.key === "Backspace") {
      if (!digits[index] && index > 0) {
        event.preventDefault()
        const next = [...digits]
        next[index - 1] = ""
        emit(next)
        refs.current[index - 1]?.focus()
      }
    } else if (event.key === "ArrowLeft" && index > 0) {
      event.preventDefault()
      refs.current[index - 1]?.focus()
    } else if (event.key === "ArrowRight" && index < 5) {
      event.preventDefault()
      refs.current[index + 1]?.focus()
    }
  }

  const handlePaste = (event) => {
    const pasted = event.clipboardData?.getData("text") || ""
    const numbers = pasted.replace(/\D/g, "").slice(0, 6)
    if (!numbers) return
    event.preventDefault()
    const next = Array.from({ length: 6 }, (_, i) => numbers[i] || "")
    emit(next)
    refs.current[Math.min(numbers.length, 5)]?.focus()
  }

  return (
    <div className="cv-otp-inputs" role="group" aria-label="Six digit verification code">
      {digits.map((digit, index) => (
        <input
          key={index}
          ref={(element) => { refs.current[index] = element }}
          id={`${idPrefix}-${index}`}
          className={`cv-otp-digit${error ? " cv-otp-digit--error" : ""}`}
          inputMode="numeric"
          autoComplete={index === 0 ? "one-time-code" : "off"}
          pattern="[0-9]*"
          maxLength={6}
          value={digit}
          disabled={disabled || loading}
          aria-label={`Digit ${index + 1} of 6`}
          aria-invalid={error ? "true" : "false"}
          onChange={(event) => handleChange(index, event.target.value)}
          onKeyDown={(event) => handleKeyDown(index, event)}
          onPaste={handlePaste}
          onFocus={(event) => event.target.select()}
        />
      ))}
    </div>
  )
}
