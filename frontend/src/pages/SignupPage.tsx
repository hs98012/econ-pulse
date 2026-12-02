import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { FormField } from '@/components/FormField'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { authApi } from '@/lib/api/endpoints'
import { errorMessage } from '@/lib/api/error-message'
import { useAuth } from '@/lib/auth/use-auth'
import { safeRedirectPath } from '@/lib/utils'

// docs/03-api-spec.md 회원가입 검증 규칙과 같은 값
const PASSWORD_MIN = 8
const PASSWORD_MAX = 72
const NICKNAME_MAX = 50
const EMAIL_MAX = 255
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

interface SignupForm {
  email: string
  password: string
  nickname: string
}

function validate(form: SignupForm): Partial<Record<keyof SignupForm, string>> {
  const errors: Partial<Record<keyof SignupForm, string>> = {}
  const email = form.email.trim()
  if (!EMAIL_PATTERN.test(email) || email.length > EMAIL_MAX) errors.email = '이메일 형식을 확인해 주세요.'
  if (form.password.length < PASSWORD_MIN || form.password.length > PASSWORD_MAX) {
    errors.password = `비밀번호는 ${PASSWORD_MIN}~${PASSWORD_MAX}자로 입력해 주세요.`
  }
  const nickname = form.nickname.trim()
  if (!nickname || nickname.length > NICKNAME_MAX) errors.nickname = `닉네임은 1~${NICKNAME_MAX}자로 입력해 주세요.`
  return errors
}

export function SignupPage() {
  const { login, user } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const redirectTo = safeRedirectPath(searchParams.get('redirect'))
  const [form, setForm] = useState<SignupForm>({ email: '', password: '', nickname: '' })
  const [submitted, setSubmitted] = useState(false)
  const errors = validate(form)
  const hasErrors = Object.keys(errors).length > 0

  // 가입 응답에는 token이 없으므로 같은 자격으로 바로 로그인한다.
  const mutation = useMutation({
    mutationFn: async () => {
      const email = form.email.trim()
      await authApi.signup({ email, password: form.password, nickname: form.nickname.trim() })
      await login({ email, password: form.password })
    },
    onSuccess: () => navigate(redirectTo, { replace: true }),
  })

  if (user && !mutation.isSuccess) {
    return <Navigate to={redirectTo} replace />
  }

  const update = (field: keyof SignupForm) => (value: string) => setForm((prev) => ({ ...prev, [field]: value }))

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!hasErrors) mutation.mutate()
  }

  const fieldError = (field: keyof SignupForm) => (submitted ? (errors[field] ?? null) : null)

  return (
    <div className="mx-auto max-w-sm pt-8">
      <h1 className="text-[28px] font-bold text-grey-900">회원가입</h1>
      <p className="mt-2 text-grey-600">가입하면 용어를 단어장에 모아 둘 수 있어요.</p>
      <form onSubmit={handleSubmit} className="mt-8 space-y-5" noValidate>
        <FormField label="이메일" htmlFor="signup-email" error={fieldError('email')}>
          <Input
            id="signup-email"
            type="email"
            autoComplete="email"
            value={form.email}
            aria-invalid={Boolean(fieldError('email'))}
            onChange={(event) => update('email')(event.target.value)}
          />
        </FormField>
        <FormField
          label="비밀번호"
          htmlFor="signup-password"
          hint={`${PASSWORD_MIN}~${PASSWORD_MAX}자`}
          error={fieldError('password')}
        >
          <Input
            id="signup-password"
            type="password"
            autoComplete="new-password"
            value={form.password}
            aria-invalid={Boolean(fieldError('password'))}
            onChange={(event) => update('password')(event.target.value)}
          />
        </FormField>
        <FormField label="닉네임" htmlFor="signup-nickname" error={fieldError('nickname')}>
          <Input
            id="signup-nickname"
            autoComplete="nickname"
            maxLength={NICKNAME_MAX}
            value={form.nickname}
            aria-invalid={Boolean(fieldError('nickname'))}
            onChange={(event) => update('nickname')(event.target.value)}
          />
        </FormField>
        {mutation.isError && (
          <p role="alert" className="text-sm font-medium text-grey-900">
            {errorMessage(mutation.error)}
          </p>
        )}
        <Button type="submit" size="lg" className="w-full" disabled={mutation.isPending}>
          {mutation.isPending ? '가입 중' : '가입하기'}
        </Button>
      </form>
      <p className="mt-6 text-center text-[15px] text-grey-600">
        이미 회원이신가요?{' '}
        <Link to={`/login?redirect=${encodeURIComponent(redirectTo)}`} className="font-semibold text-primary hover:underline">
          로그인
        </Link>
      </p>
    </div>
  )
}
