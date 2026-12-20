import Navbar from "./Navbar"
import Footer from "./Footer"
import AIMentorLazy from "../common/AIMentorLazy"
import { MentorProvider } from "../../context/MentorContext"

function PageLayout({ children }) {
  return (
    <MentorProvider>
      <div className="cv-app-shell text-[var(--cv-text)]">
        <Navbar />
        <main className="cv-main">{children}</main>
        <Footer />
        <AIMentorLazy />
      </div>
    </MentorProvider>
  )
}

export default PageLayout
