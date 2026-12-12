// Shared split layout: study-notes preview on the left, form on the right.
export default function AuthLayout({ title, subtitle, children }) {
  return (
    <main className="split">
      <aside className="panel" aria-hidden="true">
        <p className="brand">PrepNotes</p>
        <h2>Read the notes. Ask the notes. Get quizzed on them.</h2>
        <pre className="note">
{`## Terraform state

terraform {
  backend "s3" {
    bucket         = "tf-state-prod"
    key            = "network/terraform.tfstate"
    dynamodb_table = "tf-locks"
  }
}`}
        </pre>
        <div className="qa">
          <p className="q">Why use a remote backend with locking?</p>
          <p className="a">So two engineers can't apply at once and corrupt the state file.</p>
        </div>
      </aside>

      <section className="form-side">
        <div className="form-box">
          <h1>{title}</h1>
          <p className="sub">{subtitle}</p>
          {children}
        </div>
      </section>
    </main>
  )
}
