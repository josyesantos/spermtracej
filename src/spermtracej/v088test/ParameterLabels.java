package spermtracej.v088test;

final class ParameterLabels {
    static String label(String key){
        switch(key){
            case "area.min.um2": return PortableProjects.t("Área mínima (µm²)","Minimum area (µm²)");
            case "area.max.um2": return PortableProjects.t("Área máxima (µm²)","Maximum area (µm²)");
            case "length.min.um": return PortableProjects.t("Comprimento mínimo (µm)","Minimum length (µm)");
            case "length.post_cooling.min.um": return PortableProjects.t("Comprimento mínimo pós-resfriamento (µm)","Minimum post-cooling length (µm)");
            case "length.max.um": return PortableProjects.t("Comprimento máximo (µm)","Maximum length (µm)");
            case "width.min.um": return PortableProjects.t("Largura mínima (µm)","Minimum width (µm)");
            case "width.post_cooling.min.um": return PortableProjects.t("Largura mínima pós-resfriamento (µm)","Minimum post-cooling width (µm)");
            case "width.max.um": return PortableProjects.t("Largura máxima (µm)","Maximum width (µm)");
            case "window.radius.px": return PortableProjects.t("Raio da janela (px)","Window radius (px)");
            case "gaussian.sigma.px": return PortableProjects.t("Sigma gaussiano (px)","Gaussian sigma (px)");
            case "core.radius.px": return PortableProjects.t("Raio do núcleo (px)","Core radius (px)");
            case "background.inner_radius.px": return PortableProjects.t("Raio interno do fundo (px)","Inner background radius (px)");
            case "background.outer_radius.px": return PortableProjects.t("Raio externo do fundo (px)","Outer background radius (px)");
            case "background.min_samples": return PortableProjects.t("Amostras mínimas de fundo","Minimum background samples");
            case "background.sectors": return PortableProjects.t("Setores de fundo","Background sectors");
            case "background.min_sector_samples": return PortableProjects.t("Amostras mínimas por setor","Minimum samples per sector");
            case "contrast.min": return PortableProjects.t("Contraste mínimo","Minimum contrast");
            case "background.sector_variance_start": return PortableProjects.t("Início da variação setorial","Sector variation start");
            case "background.sector_variance_span": return PortableProjects.t("Amplitude da variação setorial","Sector variation span");
            case "background.smoothing.radius.sectors": return PortableProjects.t("Suavização do fundo (setores)","Background smoothing (sectors)");
            case "threshold.fraction": return PortableProjects.t("Fração do limiar","Threshold fraction");
            case "threshold.sector_fraction": return PortableProjects.t("Fração setorial do limiar","Sector threshold fraction");
            case "mask.radius.px": return PortableProjects.t("Raio da máscara (px)","Mask radius (px)");
            case "morphology.open.radius.px": return PortableProjects.t("Raio de abertura (px)","Opening radius (px)");
            case "morphology.close.radius.px": return PortableProjects.t("Raio de fechamento (px)","Closing radius (px)");
            case "seed.search_radius.px": return PortableProjects.t("Raio de busca da semente (px)","Seed search radius (px)");
            case "component.min_pixels": return PortableProjects.t("Tamanho mínimo do componente (pixels)","Minimum component size (pixels)");
            case "ellipse.min_minor.px": return PortableProjects.t("Eixo menor mínimo (px)","Minimum minor axis (px)");
            case "ellipse.max_major.px": return PortableProjects.t("Eixo maior máximo (px)","Maximum major axis (px)");
            case "contour.angles": return PortableProjects.t("Direções do contorno","Contour directions");
            case "search.offset.min.px": return PortableProjects.t("Deslocamento mínimo (px)","Minimum offset (px)");
            case "search.offset.max.px": return PortableProjects.t("Deslocamento máximo (px)","Maximum offset (px)");
            case "search.offset.step.px": return PortableProjects.t("Passo de busca (px)","Search step (px)");
            case "score.chroma_fraction": return PortableProjects.t("Fração de croma","Chroma fraction");
            case "score.chroma_min": return PortableProjects.t("Croma mínimo","Minimum chroma");
            case "score.dark_weight": return PortableProjects.t("Peso do escurecimento","Darkness weight");
            case "score.dark_scale": return PortableProjects.t("Escala de escurecimento","Darkness scale");
            case "score.offset_penalty": return PortableProjects.t("Penalidade por deslocamento","Offset penalty");
            case "background.edge_weight": return PortableProjects.t("Peso do fundo na borda","Background edge weight");
            case "background.edge_cap": return PortableProjects.t("Limite do efeito de borda","Edge cap");
            case "background.edge_probe.px": return PortableProjects.t("Distância de sondagem da borda (px)","Edge probe (px)");
            case "background.contrast_fraction": return PortableProjects.t("Fração de contraste do fundo","Background contrast fraction");
            case "search.prior_smoothness": return PortableProjects.t("Suavização da busca","Search smoothness");
            case "length.shift.max.px": return PortableProjects.t("Deslocamento máximo do comprimento (px)","Maximum length shift (px)");
            case "ellipse.variance_floor": return PortableProjects.t("Piso de variância da elipse","Ellipse variance floor");
            case "sensitivity.shift.px": return PortableProjects.t("Deslocamento de sensibilidade (px)","Sensitivity shift (px)");
            case "score.dark_probe.px": return PortableProjects.t("Sondagem de escurecimento (px)","Darkness probe (px)");
            case "score.gradient_probe.px": return PortableProjects.t("Sondagem de gradiente (px)","Gradient probe (px)");
            case "geometry.connectivity": return PortableProjects.t("Conectividade","Connectivity");
            case "geometry.ellipse.mode": return PortableProjects.t("Modo da elipse","Ellipse mode");
            case "calibration.scale_aware": return PortableProjects.t("Ajuste à escala","Scale awareness");
            case "calibration.reference_um_per_px": return PortableProjects.t("Escala de referência (µm/px)","Reference scale (µm/px)");
            case "color.space.cielab": return PortableProjects.t("Espaço de cor CIELAB","CIELAB color space");
            default: return key; // Extensions from other profile versions.
        }
    }
}
