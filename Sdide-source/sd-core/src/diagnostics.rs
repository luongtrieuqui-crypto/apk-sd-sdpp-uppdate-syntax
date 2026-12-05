use std::fmt;

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum Severity {
    Error,
    Warning,
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct Diagnostic {
    pub code: String,
    pub message: String,
    pub line: usize,
    pub column: usize,
    pub severity: Severity,
}

impl Diagnostic {
    pub fn new(
        code: impl Into<String>,
        message: impl Into<String>,
        line: usize,
        column: usize,
        severity: Severity,
    ) -> Self {
        Self {
            code: code.into(),
            message: message.into(),
            line,
            column,
            severity,
        }
    }
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct CompileFailure {
    pub diagnostics: Vec<Diagnostic>,
}

impl fmt::Display for CompileFailure {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        writeln!(
            formatter,
            "strict compilation rejected {} diagnostic(s):",
            self.diagnostics.len()
        )?;
        for (index, diagnostic) in self.diagnostics.iter().enumerate() {
            if index != 0 {
                writeln!(formatter)?;
            }
            write!(
                formatter,
                "{} {} at {}:{}: {}",
                match diagnostic.severity {
                    Severity::Error => "error",
                    Severity::Warning => "warning",
                },
                diagnostic.code,
                diagnostic.line,
                diagnostic.column,
                diagnostic.message
            )?;
        }
        Ok(())
    }
}

impl std::error::Error for CompileFailure {}

pub fn compile_strict<T>(output: T, diagnostics: Vec<Diagnostic>) -> Result<T, CompileFailure> {
    if diagnostics.is_empty() {
        Ok(output)
    } else {
        Err(CompileFailure { diagnostics })
    }
}
