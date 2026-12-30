package com.conversor.pedra.media.newsletter.infra;

final class EmailTemplateFactory {

    private EmailTemplateFactory() {}

    static String welcomeSubject() {
        return "Bem-vindo ao Pedra Media";
    }

    static String welcomePlainText(String unsubscribeUrl) {
        return """
                Ola!

                Sua inscricao na newsletter do Pedra Media foi confirmada.
                Voce recebera novidades quando lancarmos novas ferramentas gratuitas no hub.

                Para cancelar a inscricao a qualquer momento, acesse:
                %s
                """.formatted(unsubscribeUrl);
    }

    static String welcomeHtml(String unsubscribeUrl) {
        return """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <body style="font-family: Arial, sans-serif; background:#0f172a; color:#e2e8f0; padding:24px;">
                  <div style="max-width:520px; margin:0 auto; background:#1e293b; border-radius:12px; padding:28px; border:1px solid #38bdf8;">
                    <h2 style="margin-top:0; color:#38bdf8;">Bem-vindo ao Pedra Media</h2>
                    <p style="line-height:1.6;">
                      Sua inscricao foi confirmada. Avisaremos quando novas ferramentas gratuitas chegarem ao hub.
                    </p>
                    <hr style="border:none; border-top:1px solid #334155; margin:24px 0;">
                    <p style="font-size:12px; color:#94a3b8;">
                      Nao quer mais receber estes e-mails?
                      <a href="%s" style="color:#38bdf8;">Cancelar inscricao</a>.
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(unsubscribeUrl);
    }
}